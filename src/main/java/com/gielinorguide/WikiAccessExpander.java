package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

/** Adds access sections and bounded detail pages for named shortcuts and entrances. */
final class WikiAccessExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final int MAX_LINKED_ACCESS_PAGES = 4;
    private static final Pattern ACCESS_SECTION = Pattern.compile(
        "(?ims)^==\\s*(Transportation|Getting there|Access|Shortcuts?)\\s*==\\s*" +
            "(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern WIKI_LINK = Pattern.compile(
        "\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|([^\\]]*))?]]");
    private static final Pattern ACCESS_TERM = Pattern.compile(
        "(?i)\\b(?:shortcut|grapple|rocks?|entrance|bridge|rope|gate|door|passage|" +
            "tunnel|ladder)\\b");

    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiAccessExpander(OkHttpClient httpClient, Gson gson)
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
                    AccessGrounding access = parseAccess(primary.getTitle(), primary.getUrl(),
                        revisionContent(body.string()));
                    if (access == null)
                    {
                        callback.accept(base);
                        return;
                    }
                    WikiResult expanded = merge(base, access.source,
                        new ArrayList<>());
                    if (access.linkedPages.isEmpty())
                    {
                        callback.accept(expanded);
                    }
                    else
                    {
                        fetchLinkedPages(expanded, access.linkedPages, callback);
                    }
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    AccessGrounding parseAccess(String title, String sourceUrl, String wikiText)
    {
        Matcher sections = ACCESS_SECTION.matcher(wikiText == null ? "" : wikiText);
        StringBuilder excerpt = new StringBuilder();
        Set<String> linkedPages = new LinkedHashSet<>();
        String firstSection = "";
        while (sections.find())
        {
            String sectionName = sections.group(1);
            String sectionText = sections.group(2);
            String plain = plain(sectionText);
            if (plain.isEmpty())
            {
                continue;
            }
            if (firstSection.isEmpty())
            {
                firstSection = sectionName.replace(' ', '_');
            }
            excerpt.append("Verified ").append(sectionName).append(" guidance:\n")
                .append(plain).append('\n');
            Matcher links = WIKI_LINK.matcher(sectionText);
            while (links.find() && linkedPages.size() < MAX_LINKED_ACCESS_PAGES)
            {
                String page = links.group(1).trim();
                String label = links.group(2) == null ? "" : links.group(2).trim();
                if (!page.equalsIgnoreCase(title) &&
                    ACCESS_TERM.matcher(page + " " + label).find())
                {
                    linkedPages.add(page);
                }
            }
        }
        if (excerpt.length() == 0)
        {
            return null;
        }
        String text = excerpt.toString().trim();
        if (text.length() > 3000)
        {
            text = text.substring(0, 3000) + "...";
        }
        WikiSource source = new WikiSource(title + " - Access routes",
            sourceUrl.replaceFirst("#.*$", "") + "#" + firstSection, text);
        return new AccessGrounding(source, new ArrayList<>(linkedPages));
    }

    List<WikiSource> linkedSources(String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        List<WikiSource> sources = new ArrayList<>();
        if (pages == null)
        {
            return sources;
        }
        for (JsonElement element : pages)
        {
            JsonObject page = element.getAsJsonObject();
            String title = string(page, "title");
            String url = string(page, "fullurl");
            String extract = string(page, "extract").replaceAll("\\s+", " ").trim();
            if (!title.isEmpty() && !url.isEmpty() && !extract.isEmpty())
            {
                sources.add(new WikiSource(title, url,
                    extract.length() <= 1400 ? extract : extract.substring(0, 1400) + "..."));
            }
        }
        return sources;
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private void fetchLinkedPages(WikiResult base, List<String> pages,
        Consumer<WikiResult> callback)
    {
        Call call = httpClient.newCall(request(linkedPagesUrl(pages)));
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
                        ? base : merge(base, null, linkedSources(body.string())));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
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

    private static WikiResult merge(WikiResult base, WikiSource addition,
        List<WikiSource> linkedSources)
    {
        Map<String, WikiSource> sources = new LinkedHashMap<>();
        for (WikiSource source : base.getSources())
        {
            sources.put(source.getUrl(), source);
        }
        if (addition != null)
        {
            sources.put(addition.getUrl(), addition);
        }
        for (WikiSource source : linkedSources)
        {
            sources.put(source.getUrl(), source);
        }
        return new WikiResult(new ArrayList<>(sources.values()), base.isAvailable(),
            base.getDestinations());
    }

    private static String plain(String wikiText)
    {
        String text = wikiText
            .replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)]]", "$1")
            .replaceAll("\\[\\[([^\\]]+)]]", "$1")
            .replace("'''", "").replace("''", "")
            .replaceAll("(?m)^[*#:;]+\\s*", "- ");
        String previous;
        do
        {
            previous = text;
            text = text.replaceAll("(?is)\\{\\{[^{}]{0,1500}}}", " ");
        }
        while (!text.equals(previous));
        return text.replaceAll("[ \\t]+", " ")
            .replaceAll(" *\\r?\\n *", "\\n")
            .replaceAll("\\n{2,}", "\\n").trim();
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

    private static HttpUrl linkedPagesUrl(List<String> titles)
    {
        return HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("titles", String.join("|", titles))
            .addQueryParameter("prop", "extracts|info")
            .addQueryParameter("explaintext", "1")
            .addQueryParameter("exintro", "1")
            .addQueryParameter("exchars", "1400")
            .addQueryParameter("inprop", "url")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .build();
    }

    private static Request request(HttpUrl url)
    {
        return new Request.Builder().url(url)
            .header("User-Agent", "GielinorGuide RuneLite plugin access grounding")
            .build();
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    static final class AccessGrounding
    {
        private final WikiSource source;
        private final List<String> linkedPages;

        private AccessGrounding(WikiSource source, List<String> linkedPages)
        {
            this.source = source;
            this.linkedPages = linkedPages;
        }

        WikiSource getSource()
        {
            return source;
        }

        List<String> getLinkedPages()
        {
            return linkedPages;
        }
    }
}
