package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.net.ssl.SSLException;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class OpenAiClient
{
    private static final String RESPONSES_URL = "https://api.openai.com/v1/responses";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    static final int CONNECT_TIMEOUT_SECONDS = 20;
    static final int WRITE_TIMEOUT_SECONDS = 30;
    static final int READ_TIMEOUT_SECONDS = 120;
    static final int CALL_TIMEOUT_SECONDS = 150;
    private final OkHttpClient httpClient;
    private final Gson gson;
    private final OpenAiResponseParser parser;
    private final GroundedAnswerParser groundedParser;
    private volatile Call activeCall;

    public OpenAiClient(OkHttpClient httpClient, Gson gson)
    {
        // Model generation routinely takes longer than OkHttp's short defaults. Clone RuneLite's
        // managed client so only OpenAI calls receive these bounded, asynchronous timeouts.
        this.httpClient = httpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build();
        this.gson = gson;
        this.parser = new OpenAiResponseParser(gson);
        this.groundedParser = new GroundedAnswerParser(gson);
    }

    public void createResponse(String apiKey, String model, String instructions,
        List<GuideMessage> messages, Consumer<String> onSuccess, Consumer<GuideApiException> onError)
    {
        createResponse(apiKey, model, instructions, messages, null, onSuccess, onError);
    }

    void createGroundedResponse(String apiKey, String model, String instructions,
        List<GuideMessage> messages, EvidenceCatalog evidenceCatalog,
        Consumer<String> onSuccess, Consumer<GuideApiException> onError)
    {
        createResponse(apiKey, model, instructions, messages, evidenceCatalog, onSuccess, onError);
    }

    void createWikiQueryPlan(String apiKey, String model, List<GuideMessage> messages,
        Consumer<SemanticWikiQuery> onSuccess, Runnable onFallback)
    {
        JsonObject requestJson = buildWikiQueryPlanRequestJson(model, messages);
        Request request = new Request.Builder()
            .url(RESPONSES_URL)
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .post(RequestBody.create(JSON, gson.toJson(requestJson)))
            .build();
        Call call = httpClient.newCall(request);
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                clearActiveCall(call);
                if (!call.isCanceled())
                {
                    onFallback.run();
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    String responseText = body == null ? "" : body.string();
                    if (!response.isSuccessful())
                    {
                        onFallback.run();
                        return;
                    }
                    onSuccess.accept(SemanticWikiQuery.parse(gson,
                        parser.parse(responseText)));
                }
                catch (IOException | RuntimeException exception)
                {
                    onFallback.run();
                }
                finally
                {
                    clearActiveCall(call);
                }
            }
        });
    }

    private void createResponse(String apiKey, String model, String instructions,
        List<GuideMessage> messages, EvidenceCatalog evidenceCatalog,
        Consumer<String> onSuccess, Consumer<GuideApiException> onError)
    {
        JsonObject requestJson = buildRequestJson(model, instructions, messages,
            evidenceCatalog != null);

        Request request = new Request.Builder()
            .url(RESPONSES_URL)
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .post(RequestBody.create(JSON, gson.toJson(requestJson)))
            .build();

        Call call = httpClient.newCall(request);
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                clearActiveCall(call);
                if (!call.isCanceled())
                {
                    onError.accept(new GuideApiException(friendlyConnectionError(exception)));
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    String responseText = body == null ? "" : body.string();
                    if (!response.isSuccessful())
                    {
                        onError.accept(new GuideApiException(friendlyHttpError(response.code(), responseText)));
                        return;
                    }
                    String answer = parser.parse(responseText);
                    onSuccess.accept(evidenceCatalog == null ? answer :
                        groundedParser.parse(answer, evidenceCatalog));
                }
                catch (IOException | RuntimeException exception)
                {
                    onError.accept(new GuideApiException("OpenAI returned a response the guide could not read. Please try again."));
                }
                finally
                {
                    clearActiveCall(call);
                }
            }
        });
    }

    static JsonObject buildRequestJson(String model, String instructions,
        List<GuideMessage> messages, boolean grounded)
    {
        JsonObject requestJson = new JsonObject();
        requestJson.addProperty("model", model);
        requestJson.addProperty("instructions", instructions);
        requestJson.addProperty("store", false);
        requestJson.addProperty("prompt_cache_key", "gielinor-guide-public-grounding-v1");
        requestJson.addProperty("max_output_tokens", 1000);
        if (model.equals("gpt-5.6") || model.startsWith("gpt-5.6-") ||
            model.startsWith("gpt-5.4"))
        {
            JsonObject reasoning = new JsonObject();
            reasoning.addProperty("effort", "medium");
            requestJson.add("reasoning", reasoning);
        }
        JsonObject text = new JsonObject();
        text.addProperty("verbosity", "low");
        if (grounded)
        {
            text.add("format", groundedFormat());
        }
        requestJson.add("text", text);

        JsonArray input = new JsonArray();
        for (GuideMessage message : messages)
        {
            JsonObject item = new JsonObject();
            item.addProperty("role", message.getRole().getApiName());
            item.addProperty("content", message.getText());
            input.add(item);
        }
        requestJson.add("input", input);
        return requestJson;
    }

    static JsonObject buildWikiQueryPlanRequestJson(String model,
        List<GuideMessage> messages)
    {
        JsonObject request = buildRequestJson(model,
            "Normalize the latest player message into one concise Old School RuneScape Wiki " +
                "page title or search subject. Use conversation only to resolve genuine " +
                "follow-ups. Classify the player's intent as acquisition, purpose, comparison, " +
                "quest, diary, training, or general. Use diary for an Achievement Diary, one " +
                "of its tiers, or one or more diary tasks; normalize a named tier as " +
                "'<Area> Diary#<Easy|Medium|Hard|Elite>'. Acquisition includes any wording whose practical " +
                "goal is obtaining, making, assembling, or unlocking something. Do not answer " +
                "the question and do not include search instructions in query.",
            messages, false);
        request.addProperty("max_output_tokens", 100);
        request.addProperty("prompt_cache_key", "gielinor-guide-query-router-v1");
        if (request.has("reasoning"))
        {
            request.getAsJsonObject("reasoning").addProperty("effort", "low");
        }
        request.getAsJsonObject("text").add("format", wikiQueryPlanFormat());
        return request;
    }

    private static JsonObject wikiQueryPlanFormat()
    {
        JsonObject intent = stringSchema();
        JsonArray values = new JsonArray();
        for (String value : new String[]{"acquisition", "purpose", "comparison",
            "quest", "diary", "training", "general"})
        {
            values.add(value);
        }
        intent.add("enum", values);
        JsonObject properties = new JsonObject();
        properties.add("query", stringSchema());
        properties.add("intent", intent);
        JsonObject format = new JsonObject();
        format.addProperty("type", "json_schema");
        format.addProperty("name", "wiki_query_plan");
        format.addProperty("strict", true);
        format.add("schema", objectSchema(properties, "query", "intent"));
        return format;
    }

    private static JsonObject groundedFormat()
    {
        JsonObject citationProperties = new JsonObject();
        citationProperties.add("source_id", stringSchema());
        citationProperties.add("quote", stringSchema());
        JsonObject citation = objectSchema(citationProperties, "source_id", "quote");

        JsonObject evidence = new JsonObject();
        evidence.addProperty("type", "array");
        evidence.add("items", citation);
        evidence.addProperty("maxItems", 3);

        JsonObject statementProperties = new JsonObject();
        statementProperties.add("text", stringSchema());
        statementProperties.add("evidence", evidence);
        JsonObject statement = objectSchema(statementProperties, "text", "evidence");

        JsonObject statements = new JsonObject();
        statements.addProperty("type", "array");
        statements.add("items", statement);
        statements.addProperty("minItems", 1);
        statements.addProperty("maxItems", 8);

        JsonObject rootProperties = new JsonObject();
        rootProperties.add("statements", statements);

        JsonObject format = new JsonObject();
        format.addProperty("type", "json_schema");
        format.addProperty("name", "grounded_guide_answer");
        format.addProperty("strict", true);
        format.add("schema", objectSchema(rootProperties, "statements"));
        return format;
    }

    private static JsonObject stringSchema()
    {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "string");
        return schema;
    }

    private static JsonObject objectSchema(JsonObject properties, String... requiredNames)
    {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");
        schema.add("properties", properties);
        JsonArray required = new JsonArray();
        for (String name : requiredNames)
        {
            required.add(name);
        }
        schema.add("required", required);
        schema.addProperty("additionalProperties", false);
        return schema;
    }

    public void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private void clearActiveCall(Call completedCall)
    {
        if (activeCall == completedCall)
        {
            activeCall = null;
        }
    }

    int connectTimeoutMillis()
    {
        return httpClient.connectTimeoutMillis();
    }

    int readTimeoutMillis()
    {
        return httpClient.readTimeoutMillis();
    }

    int callTimeoutMillis()
    {
        return httpClient.callTimeoutMillis();
    }

    static String friendlyConnectionError(IOException exception)
    {
        Throwable cause = exception;
        while (cause != null)
        {
            if (cause instanceof UnknownHostException)
            {
                return "OpenAI could not be found (DNS). Check your connection, VPN, or DNS settings and try again.";
            }
            if (cause instanceof SocketTimeoutException)
            {
                return "The OpenAI connection timed out. Check your connection or VPN and try again.";
            }
            if (cause instanceof SSLException)
            {
                return "A secure connection to OpenAI could not be established (TLS). Check your system clock and security software.";
            }
            if (cause instanceof ConnectException)
            {
                return "The OpenAI connection was blocked or refused. Check your firewall, VPN, or security software and try again.";
            }
            cause = cause.getCause();
        }
        return "The OpenAI connection closed unexpectedly (network). Try again, then check your firewall, VPN, or security software.";
    }

    private String friendlyHttpError(int status, String body)
    {
        if (status == 401 || status == 403)
        {
            return "The OpenAI API key was not accepted. Check the key in RuneLite settings and try again.";
        }
        if (status == 429)
        {
            return "OpenAI is rate-limiting this key or its API credits are unavailable. Check your OpenAI Platform billing and try again shortly.";
        }
        if (status >= 500)
        {
            return "OpenAI is temporarily unavailable. Please try again shortly.";
        }
        try
        {
            JsonObject root = gson.fromJson(body, JsonObject.class);
            JsonObject error = root == null ? null : root.getAsJsonObject("error");
            String type = error == null || error.get("type") == null ? "" : error.get("type").getAsString();
            if ("invalid_request_error".equals(type))
            {
                return "OpenAI rejected the request. Check the configured model name and try again.";
            }
        }
        catch (RuntimeException ignored)
        {
            // Deliberately avoid surfacing raw server responses, which can be technical or sensitive.
        }
        return "OpenAI could not answer that request (error " + status + "). Please try again.";
    }
}
