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
    }

    public void createResponse(String apiKey, String model, String instructions,
        List<GuideMessage> messages, Consumer<String> onSuccess, Consumer<GuideApiException> onError)
    {
        JsonObject requestJson = new JsonObject();
        requestJson.addProperty("model", model);
        requestJson.addProperty("instructions", instructions);
        requestJson.addProperty("store", false);
        requestJson.addProperty("prompt_cache_key", "gielinor-guide-public-grounding-v1");
        requestJson.addProperty("max_output_tokens", 700);
        if (model.startsWith("gpt-5.6-") || model.startsWith("gpt-5.4"))
        {
            JsonObject reasoning = new JsonObject();
            reasoning.addProperty("effort", "low");
            requestJson.add("reasoning", reasoning);
        }
        JsonObject text = new JsonObject();
        text.addProperty("verbosity", "low");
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
                    onSuccess.accept(parser.parse(responseText));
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
