package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Extracts requirements and required items from a quest's live Quest details template. */
final class WikiQuestRequirementExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final Pattern FIELD = Pattern.compile(
        "(?ims)^\\|\\s*(requirements|items)\\s*=\\s*(.*?)(?=^\\|\\s*[a-zA-Z][a-zA-Z0-9]*\\s*=|^}}|\\z)");
    private static final Pattern SKILL = Pattern.compile(
        "(?i)\\{\\{\\s*SCP\\s*\\|\\s*([^|}]+)\\s*\\|\\s*([^|}]+)[^}]*}}");
    private static final Pattern LINK_WITH_LABEL = Pattern.compile(
        "\\[\\[[^|\\]]+\\|([^\\]]+)]]");
    private static final Pattern LINK = Pattern.compile("\\[\\[([^#|\\]]+)(?:#[^|\\]]*)?]]");

    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiQuestRequirementExpander(OkHttpClient httpClient, Gson gson)
    {
        this.httpClient = httpClient;
        this.gson = gson;
    }

    void expand(WikiResult base, Consumer<WikiResult> callback)
    {
        WikiSource primary = base.getPrimarySource();
        if (primary == null)
        {
            callback.accept(base);
            return;
        }
        expandPage(base, primary.getTitle(), primary.getUrl(), callback);
    }

    void expandPage(WikiResult base, String title, String sourceUrl,
        Consumer<WikiResult> callback)
    {
        Call call = httpClient.newCall(request(rawPageUrl(title)));
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                if (!call.isCanceled())
                {
                    callback.accept(base);
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    if (!response.isSuccessful() || body == null)
                    {
                        callback.accept(base);
                        return;
                    }
                    WikiSource requirements = parse(title, sourceUrl,
                        revisionContent(body.string()));
                    callback.accept(requirements == null ? base : merge(base, requirements));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    WikiSource parse(String title, String sourceUrl, String wikiText)
    {
        Matcher fields = FIELD.matcher(wikiText == null ? "" : wikiText);
        Map<String, String> values = new LinkedHashMap<>();
        while (fields.find())
        {
            values.put(fields.group(1).toLowerCase(), plain(fields.group(2)));
        }
        String requirements = values.get("requirements");
        if (requirements == null || requirements.isEmpty())
        {
            return null;
        }
        StringBuilder excerpt = new StringBuilder("Verified quest requirements:\n")
            .append(requirements);
        String items = values.get("items");
        if (items != null && !items.isEmpty())
        {
            excerpt.append("\nVerified required items:\n").append(items);
        }
        return new WikiSource(title + " - Requirements",
            sourceUrl.replaceFirst("#.*$", "") + "#Details", excerpt.toString());
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private String revisionContent(String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        if (pages == null || pages.size() == 0)
        {
            return "";
        }
        JsonArray revisions = pages.get(0).getAsJsonObject().getAsJsonArray("revisions");
        if (revisions == null || revisions.size() == 0)
        {
            return "";
        }
        JsonObject slots = revisions.get(0).getAsJsonObject().getAsJsonObject("slots");
        JsonObject main = slots == null ? null : slots.getAsJsonObject("main");
        return main == null ? "" : string(main, "content");
    }

    private static String plain(String wikiText)
    {
        Matcher skills = SKILL.matcher(wikiText);
        StringBuffer replacedSkills = new StringBuffer();
        while (skills.find())
        {
            skills.appendReplacement(replacedSkills, Matcher.quoteReplacement(
                skills.group(2).trim() + " " + skills.group(1).trim()));
        }
        skills.appendTail(replacedSkills);
        String text = replacedSkills.toString()
            .replaceAll("(?i)\\{\\{\\s*Boostable\\s*\\|\\s*no\\s*}}", " (not boostable)")
            .replaceAll("(?i)\\{\\{\\s*Boostable\\s*\\|\\s*yes\\s*}}", " (boostable)")
            .replaceAll("(?i)\\{\\{\\s*Questreqstart\\s*\\|\\s*yes\\s*}}", " (required to start)");
        text = LINK_WITH_LABEL.matcher(text).replaceAll("$1");
        text = LINK.matcher(text).replaceAll("$1");
        text = text.replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", "")
            .replaceAll("(?is)\\{\\{[^{}]{0,1000}}}", "")
            .replace("'''", "").replace("''", "")
            .replaceAll("(?m)^\\*+\\s*", "- ")
            .replaceAll("[ \\t]+", " ")
            .replaceAll(" *\\r?\\n *", "\n")
            .replaceAll("\\n{2,}", "\n").trim();
        return text.length() <= 3000 ? text : text.substring(0, 3000) + "...";
    }

    private static WikiResult merge(WikiResult base, WikiSource addition)
    {
        Map<String, WikiSource> sources = new LinkedHashMap<>();
        for (WikiSource source : base.getSources())
        {
            sources.put(source.getUrl(), source);
        }
        sources.put(addition.getUrl(), addition);
        return new WikiResult(new ArrayList<>(sources.values()), base.isAvailable());
    }

    private static HttpUrl rawPageUrl(String title)
    {
        return HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("titles", title)
            .addQueryParameter("prop", "revisions")
            .addQueryParameter("rvprop", "content")
            .addQueryParameter("rvslots", "main")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .build();
    }

    private static Request request(HttpUrl url)
    {
        return new Request.Builder().url(url)
            .header("User-Agent", "GielinorGuide RuneLite plugin quest grounding")
            .build();
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }
}
