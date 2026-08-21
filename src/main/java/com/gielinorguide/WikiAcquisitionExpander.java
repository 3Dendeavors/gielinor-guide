package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.LinkedHashSet;
import java.util.Set;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

final class WikiAcquisitionExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final int MAX_COMPONENTS = 8;
    private static final Pattern CREATION_SECTION = Pattern.compile(
        "(?ims)^==\\s*Creation\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern FIELD = Pattern.compile(
        "(?m)^\\|\\s*([a-zA-Z][a-zA-Z0-9]*)\\s*=\\s*([^\\r\\n]*)");
    private static final Pattern LINK_TITLE = Pattern.compile(
        "(?is)<a\\b[^>]*\\btitle=\"([^\"]+)\"");

    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiAcquisitionExpander(OkHttpClient httpClient, Gson gson)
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
                    RecipeGrounding recipe = parseCreation(primary.getTitle(),
                        primary.getUrl(), revisionContent(body.string()));
                    if (recipe == null)
                    {
                        fetchRenderedGoal(base, primary, callback);
                        return;
                    }
                    WikiResult withRecipe = merge(base, recipe.source, new ArrayList<>());
                    if (recipe.components.isEmpty())
                    {
                        callback.accept(withRecipe);
                        return;
                    }
                    fetchComponents(withRecipe, recipe.components, callback);
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    RecipeGrounding parseCreation(String title, String sourceUrl, String wikiText)
    {
        Matcher sectionMatcher = CREATION_SECTION.matcher(wikiText == null ? "" : wikiText);
        if (!sectionMatcher.find())
        {
            return null;
        }
        Map<String, String> fields = new LinkedHashMap<>();
        Matcher fieldMatcher = FIELD.matcher(sectionMatcher.group(1));
        while (fieldMatcher.find())
        {
            fields.put(fieldMatcher.group(1).toLowerCase(), clean(fieldMatcher.group(2)));
        }

        List<String> components = new ArrayList<>();
        List<String> materials = new ArrayList<>();
        for (int i = 1; i <= MAX_COMPONENTS; i++)
        {
            String material = fields.get("mat" + i);
            if (material == null || material.isEmpty())
            {
                continue;
            }
            String quantity = fields.get("mat" + i + "quantity");
            if (quantity == null || quantity.isEmpty())
            {
                quantity = "1";
            }
            materials.add(quantity + " x " + material);
            components.add(material);
        }
        if (materials.isEmpty())
        {
            return null;
        }

        List<String> requirements = new ArrayList<>();
        for (int i = 1; i <= 3; i++)
        {
            String skill = fields.get("skill" + i);
            String level = fields.get("skill" + i + "lvl");
            if (skill != null && level != null)
            {
                String boostable = fields.get("skill" + i + "boostable");
                requirements.add(level + " " + skill +
                    ("no".equalsIgnoreCase(boostable) ? " (not boostable)" : ""));
            }
        }
        String excerpt = "Verified Creation recipe" +
            (requirements.isEmpty() ? "" : "; requires " + String.join(", ", requirements)) +
            "; materials: " + String.join(", ", materials) + ".";
        String url = sourceUrl.replaceFirst("#.*$", "") + "#Creation";
        return new RecipeGrounding(new WikiSource(title + " - Creation", url, excerpt),
            components);
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private void fetchComponents(WikiResult base, List<String> components,
        Consumer<WikiResult> callback)
    {
        HttpUrl url = HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("titles", String.join("|", components))
            .addQueryParameter("prop", "extracts|info")
            .addQueryParameter("explaintext", "1")
            .addQueryParameter("exintro", "1")
            .addQueryParameter("exchars", "500")
            .addQueryParameter("exlimit", Integer.toString(components.size()))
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
                    if (!response.isSuccessful() || body == null)
                    {
                        callback.accept(base);
                        return;
                    }
                    callback.accept(merge(base, null, componentSources(body.string())));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    private void fetchRenderedGoal(WikiResult base, WikiSource primary,
        Consumer<WikiResult> callback)
    {
        HttpUrl url = HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "parse")
            .addQueryParameter("page", primary.getTitle())
            .addQueryParameter("prop", "text")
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
                    if (!response.isSuccessful() || body == null)
                    {
                        callback.accept(base);
                        return;
                    }
                    RecipeGrounding goal = parseRenderedGoal(primary.getTitle(),
                        primary.getUrl(), renderedHtml(body.string()));
                    if (goal == null)
                    {
                        callback.accept(base);
                        return;
                    }
                    WikiResult withGoal = merge(base, goal.source, new ArrayList<>());
                    if (goal.components.isEmpty())
                    {
                        callback.accept(withGoal);
                    }
                    else
                    {
                        fetchComponents(withGoal, goal.components, callback);
                    }
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    RecipeGrounding parseRenderedGoal(String title, String sourceUrl, String html)
    {
        if (html == null || html.isEmpty())
        {
            return null;
        }
        String lower = html.toLowerCase();
        int creation = lower.indexOf("creation");
        int itemSources = lower.indexOf("item sources");
        int focus = creation >= 0 ? creation : itemSources;
        if (focus < 0)
        {
            return null;
        }
        int start = Math.max(0, focus - 400);
        int end = Math.min(html.length(), focus + 18000);
        String focusedHtml = html.substring(start, end);
        String componentHtml = html.substring(Math.max(0, focus - 300), end);
        String text = htmlToText(focusedHtml);
        if (text.length() > 3200)
        {
            text = text.substring(0, 3200) + "...";
        }

        Set<String> linkedPages = new LinkedHashSet<>();
        Matcher links = LINK_TITLE.matcher(componentHtml);
        while (links.find() && linkedPages.size() < MAX_COMPONENTS)
        {
            String linkedTitle = htmlEntityDecode(links.group(1)).trim();
            String normalized = linkedTitle.toLowerCase();
            if (!linkedTitle.equalsIgnoreCase(title) &&
                !normalized.startsWith("file:") && !normalized.startsWith("category:") &&
                !normalized.contains("edit section") && !linkedTitle.isEmpty())
            {
                linkedPages.add(linkedTitle);
            }
        }
        WikiSource source = new WikiSource(title + " - goal details",
            sourceUrl.replaceFirst("#.*$", "") +
                (creation >= 0 ? "#Creation" : "#Item_sources"),
            "Verified rendered recipe and acquisition details: " + text);
        return new RecipeGrounding(source, new ArrayList<>(linkedPages));
    }

    private List<WikiSource> componentSources(String json)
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
                String extract = string(page, "extract").replaceAll("\\s+", " ").trim();
                if (!title.isEmpty() && !url.isEmpty() && !extract.isEmpty())
                {
                    sources.add(new WikiSource(title, url, extract));
                }
            }
        }
        return sources;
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

    private String renderedHtml(String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject parse = root == null ? null : root.getAsJsonObject("parse");
        return parse == null ? "" : string(parse, "text");
    }

    private static WikiResult merge(WikiResult base, WikiSource recipe,
        List<WikiSource> componentSources)
    {
        Map<String, WikiSource> sources = new LinkedHashMap<>();
        for (WikiSource source : base.getSources())
        {
            sources.put(source.getUrl(), source);
        }
        if (recipe != null)
        {
            sources.put(recipe.getUrl(), recipe);
        }
        for (WikiSource source : componentSources)
        {
            sources.put(source.getUrl(), source);
        }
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
            .header("User-Agent", "GielinorGuide RuneLite plugin acquisition grounding")
            .build();
    }

    private static String clean(String value)
    {
        return value.replaceAll("(?i)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)\\]\\]", "$1")
            .replaceAll("\\[\\[([^\\]]+)\\]\\]", "$1")
            .replace("'''", "").replace("''", "")
            .replaceAll("\\s+", " ").trim();
    }

    private static String htmlToText(String html)
    {
        return htmlEntityDecode(html
            .replaceAll("(?is)<script\\b[^>]*>.*?</script>|<style\\b[^>]*>.*?</style>", " ")
            .replaceAll("(?i)<br\\s*/?>|</p>|</tr>|</li>|</h[1-6]>", "\\n")
            .replaceAll("(?is)<[^>]+>", " "))
            .replaceAll("[ \\t\\x0B\\f\\r]+", " ")
            .replaceAll(" *\\n *", "\\n")
            .replaceAll("\\n{2,}", "\\n")
            .trim();
    }

    private static String htmlEntityDecode(String value)
    {
        return value.replace("&times;", "×").replace("&nbsp;", " ")
            .replace("&amp;", "&").replace("&quot;", "\"")
            .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">");
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    static final class RecipeGrounding
    {
        private final WikiSource source;
        private final List<String> components;

        private RecipeGrounding(WikiSource source, List<String> components)
        {
            this.source = source;
            this.components = components;
        }

        WikiSource getSource()
        {
            return source;
        }

        List<String> getComponents()
        {
            return components;
        }
    }
}
