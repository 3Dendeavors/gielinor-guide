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

/** Adds verified combat and location-comparison sections from a Slayer task page. */
final class WikiSlayerTaskExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final Pattern SECTION = Pattern.compile(
        "(?ims)^==\\s*(Location Comparison|Safespots)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern MAP_TEMPLATE = Pattern.compile(
        "(?is)\\{\\{\\s*Map\\b.*?}}\\s*");

    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiSlayerTaskExpander(OkHttpClient httpClient, Gson gson)
    {
        this.httpClient = httpClient;
        this.gson = gson;
    }

    void expand(WikiResult base, Consumer<WikiResult> callback)
    {
        if (base.getSources().isEmpty())
        {
            callback.accept(base);
            return;
        }
        WikiSource primary = base.getSources().get(0);
        Call call = httpClient.newCall(request(rawPageUrl(primary.getTitle())));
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
                    WikiSource detail = parse(primary.getTitle(), primary.getUrl(),
                        revisionContent(body.string()));
                    callback.accept(detail == null ? base : merge(base, detail));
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
        String text = wikiText == null ? "" : wikiText;
        StringBuilder details = new StringBuilder();
        int firstSection = text.indexOf("==Slayer Unlocks==");
        if (firstSection > 0)
        {
            String introduction = text.substring(0, firstSection);
            int infoboxEnd = introduction.indexOf("}}\n");
            if (infoboxEnd >= 0)
            {
                introduction = introduction.substring(infoboxEnd + 3);
            }
            details.append("Verified task combat guidance:\n")
                .append(plain(introduction));
        }
        Matcher sections = SECTION.matcher(text);
        while (sections.find())
        {
            String sectionText = plain(sections.group(2));
            if (!sectionText.isEmpty())
            {
                details.append("\nVerified ").append(sections.group(1)).append(":\n")
                    .append(sectionText);
            }
        }
        if (details.length() == 0)
        {
            return null;
        }
        String excerpt = details.length() <= 6500 ? details.toString() :
            details.substring(0, 6500) + "...";
        return new WikiSource(title + " - Combat and location comparison",
            sourceUrl.replaceFirst("#.*$", "") + "#Location_Comparison", excerpt);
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
        String text = MAP_TEMPLATE.matcher(wikiText).replaceAll(" ")
            .replaceAll("(?i)\\{\\{\\s*Yes\\s*}}", "Yes")
            .replaceAll("(?i)\\{\\{\\s*No\\s*}}", "No")
            .replaceAll("(?is)\\[\\[File:[^]]+]]", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)]]", "$1")
            .replaceAll("\\[\\[([^#|\\]]+)(?:#[^|\\]]*)?]]", "$1")
            .replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("(?is)<[^>]+>", " ")
            .replaceAll("(?is)\\{\\{[^{}]{0,1000}}}", " ")
            .replace("'''", "").replace("''", "")
            .replaceAll("(?m)^\\{\\|.*$|^\\|}.*$|^\\|-.*$", "")
            .replaceAll("(?m)^!+\\s*", "")
            .replaceAll("(?m)^\\|+\\s*", "- ")
            .replaceAll("(?m)^\\*+\\s*", "  - ")
            .replaceAll("[ \\t]+", " ")
            .replaceAll(" *\\r?\\n *", "\n")
            .replaceAll("\\n{2,}", "\n").trim();
        return text;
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
            .header("User-Agent", "GielinorGuide RuneLite plugin Slayer grounding")
            .build();
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }
}
