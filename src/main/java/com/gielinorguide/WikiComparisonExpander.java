package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Adds a small, reviewable set of candidate pages for questions which ask the
 * model to compare a category. Candidate facts still come from the live Wiki;
 * this class only records which pages form a useful comparison set.
 */
final class WikiComparisonExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final Map<String, List<String>> CANDIDATES;

    static
    {
        Map<String, List<String>> candidates = new LinkedHashMap<>();
        candidates.put("Pet", Arrays.asList("Kitten", "Gertrude's Cat"));
        candidates.put("Slayer Master", Arrays.asList(
            "Mortimer", "Slayer reward point", "Slayer training"));
        candidates.put("Slayer reward point", Arrays.asList(
            "Mortimer", "Slayer Master", "Slayer training"));
        candidates.put("Slayer training", Arrays.asList(
            "Mortimer", "Slayer Master", "Slayer reward point"));
        candidates.put("Slayer helmet", Arrays.asList(
            "Mortimer", "Slayer Master", "Slayer reward point"));
        candidates.put("Mortimer", Arrays.asList(
            "Slayer Master", "Slayer reward point", "Slayer training"));
        CANDIDATES = Collections.unmodifiableMap(candidates);
    }

    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiComparisonExpander(OkHttpClient httpClient, Gson gson)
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
        List<String> pages = candidatePages(primary.getTitle());
        if (pages.isEmpty())
        {
            callback.accept(base);
            return;
        }
        HttpUrl url = HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("titles", String.join("|", pages))
            .addQueryParameter("prop", "extracts|info")
            .addQueryParameter("explaintext", "1")
            // MediaWiki only returns one whole-page extract in a multi-title
            // query. Intro extracts are available for every candidate and
            // contain the acquisition facts needed for comparisons.
            .addQueryParameter("exintro", "1")
            .addQueryParameter("exchars", "1400")
            .addQueryParameter("exlimit", Integer.toString(pages.size()))
            .addQueryParameter("inprop", "url")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .build();
        Call call = httpClient.newCall(request(url));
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
                    callback.accept(!response.isSuccessful() || body == null
                        ? base : merge(base, parseSources(body.string())));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    static List<String> candidatePages(String primaryTitle)
    {
        List<String> pages = CANDIDATES.get(primaryTitle);
        return pages == null ? Collections.emptyList() : pages;
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private List<WikiSource> parseSources(String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        List<WikiSource> sources = new ArrayList<>();
        if (pages != null)
        {
            for (JsonElement element : pages)
            {
                JsonObject page = element.getAsJsonObject();
                String title = string(page, "title");
                String url = string(page, "fullurl");
                String excerpt = string(page, "extract").replaceAll("\\s+", " ").trim();
                if (!title.isEmpty() && !url.isEmpty() && !excerpt.isEmpty())
                {
                    sources.add(new WikiSource(title, url, excerpt));
                }
            }
        }
        return sources;
    }

    private static WikiResult merge(WikiResult base, List<WikiSource> additions)
    {
        Map<String, WikiSource> sources = new LinkedHashMap<>();
        for (WikiSource source : base.getSources())
        {
            sources.put(source.getUrl(), source);
        }
        for (WikiSource source : additions)
        {
            sources.put(source.getUrl(), source);
        }
        return new WikiResult(new ArrayList<>(sources.values()), base.isAvailable());
    }

    private static Request request(HttpUrl url)
    {
        return new Request.Builder().url(url)
            .header("User-Agent", "GielinorGuide RuneLite plugin comparison grounding")
            .build();
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }
}
