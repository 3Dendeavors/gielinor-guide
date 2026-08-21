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

final class WikiPurposeExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final int MAX_LINKED_USES = 8;
    private static final Pattern USES_SECTION = Pattern.compile(
        "(?ims)^==\\s*(Uses|Charging|Recharging)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern PURPOSE_SECTION = Pattern.compile(
        "(?ims)^==\\s*(Destinations|Products|Creation|Upgrading)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern WIKI_LINK = Pattern.compile(
        "\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|[^\\]]*)?\\]\\]");
    private static final Pattern PLINK = Pattern.compile(
        "(?i)\\{\\{\\s*plink\\s*\\|\\s*([^|}]+)[^}]*\\}\\}");

    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiPurposeExpander(OkHttpClient httpClient, Gson gson)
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
                    UsesGrounding uses = parseUses(primary.getTitle(), primary.getUrl(),
                        revisionContent(body.string()));
                    if (uses == null)
                    {
                        callback.accept(base);
                        return;
                    }
                    WikiResult withUses = merge(base, uses.source, new ArrayList<>());
                    if (uses.linkedPages.isEmpty())
                    {
                        callback.accept(withUses);
                    }
                    else
                    {
                        fetchLinkedUses(withUses, uses.linkedPages, callback);
                    }
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    UsesGrounding parseUses(String title, String sourceUrl, String wikiText)
    {
        String text = wikiText == null ? "" : wikiText;
        Matcher section = USES_SECTION.matcher(text);
        if (!section.find())
        {
            return parsePurposeOverview(title, sourceUrl, text);
        }
        String heading = section.group(1);
        String sectionText = section.group(2);
        Set<String> linkedPages = new LinkedHashSet<>();
        if ("Uses".equalsIgnoreCase(heading))
        {
            Matcher plinks = PLINK.matcher(sectionText);
            while (plinks.find() && linkedPages.size() < MAX_LINKED_USES)
            {
                linkedPages.add(plinks.group(1).trim());
            }
            Matcher links = WIKI_LINK.matcher(sectionText);
            while (links.find() && linkedPages.size() < MAX_LINKED_USES)
            {
                String linked = links.group(1).trim();
                if (!linked.isEmpty() && !linked.equalsIgnoreCase(title) &&
                    !linked.toLowerCase().startsWith("file:"))
                {
                    linkedPages.add(linked);
                }
            }
        }
        String plain = plain(sectionText);
        if (plain.length() > 2200)
        {
            plain = plain.substring(0, 2200) + "...";
        }
        WikiSource source = new WikiSource(title + " - " + heading,
            sourceUrl.replaceFirst("#.*$", "") + "#" + heading, plain);
        return new UsesGrounding(source, new ArrayList<>(linkedPages));
    }

    private UsesGrounding parsePurposeOverview(String title, String sourceUrl, String text)
    {
        int firstHeading = text.indexOf("==");
        String introduction = firstHeading < 0 ? text : text.substring(0, firstHeading);
        StringBuilder relevant = new StringBuilder(stripLeadingTemplates(introduction));
        Matcher sections = PURPOSE_SECTION.matcher(text);
        while (sections.find())
        {
            relevant.append('\n').append(sections.group(1)).append(":\n")
                .append(sections.group(2));
        }
        String raw = relevant.toString();
        String purpose = plain(raw);
        if (purpose.isEmpty())
        {
            return null;
        }
        if (purpose.length() > 2600)
        {
            purpose = purpose.substring(0, 2600) + "...";
        }
        Set<String> linkedPages = new LinkedHashSet<>();
        Matcher plinks = PLINK.matcher(raw);
        while (plinks.find() && linkedPages.size() < MAX_LINKED_USES)
        {
            linkedPages.add(plinks.group(1).trim());
        }
        Matcher links = WIKI_LINK.matcher(raw);
        while (links.find() && linkedPages.size() < MAX_LINKED_USES)
        {
            String linked = links.group(1).trim();
            if (!linked.isEmpty() && !linked.equalsIgnoreCase(title) &&
                !linked.toLowerCase().startsWith("file:"))
            {
                linkedPages.add(linked);
            }
        }
        WikiSource source = new WikiSource(title + " - Purpose",
            sourceUrl.replaceFirst("#.*$", ""), purpose);
        return new UsesGrounding(source, new ArrayList<>(linkedPages));
    }

    private static String plain(String text)
    {
        return text
            .replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("(?i)\\{\\{\\s*plink\\s*\\|\\s*([^|}]+)[^}]*\\}\\}", "$1")
            .replaceAll("(?is)\\{\\{[^{}]{0,1000}\\}\\}", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)\\]\\]", "$1")
            .replaceAll("\\[\\[([^\\]]+)\\]\\]", "$1")
            .replace("'''", "").replace("''", "")
            .replaceAll("(?m)^[*#:;]+\\s*", "- ")
            .replaceAll("\\s+", " ").trim();
    }

    private static String stripLeadingTemplates(String text)
    {
        String value = text == null ? "" : text.trim();
        while (value.startsWith("{{"))
        {
            int depth = 0;
            int end = -1;
            for (int i = 0; i + 1 < value.length(); i++)
            {
                String pair = value.substring(i, i + 2);
                if ("{{".equals(pair))
                {
                    depth++;
                    i++;
                }
                else if ("}}".equals(pair))
                {
                    depth--;
                    i++;
                    if (depth == 0)
                    {
                        end = i + 1;
                        break;
                    }
                }
            }
            if (end < 0)
            {
                break;
            }
            value = value.substring(end).trim();
        }
        return value;
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private void fetchLinkedUses(WikiResult base, List<String> pages,
        Consumer<WikiResult> callback)
    {
        HttpUrl url = HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("titles", String.join("|", pages))
            .addQueryParameter("prop", "extracts|info")
            .addQueryParameter("explaintext", "1")
            .addQueryParameter("exintro", "1")
            .addQueryParameter("exchars", "700")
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
                    callback.accept(!response.isSuccessful() || body == null ? base :
                        merge(base, null, sources(body.string())));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    private List<WikiSource> sources(String json)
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

    private static WikiResult merge(WikiResult base, WikiSource useSource,
        List<WikiSource> relatedSources)
    {
        Map<String, WikiSource> merged = new LinkedHashMap<>();
        for (WikiSource source : base.getSources())
        {
            merged.put(source.getUrl(), source);
        }
        if (useSource != null)
        {
            merged.put(useSource.getUrl(), useSource);
        }
        for (WikiSource source : relatedSources)
        {
            merged.put(source.getUrl(), source);
        }
        return new WikiResult(new ArrayList<>(merged.values()), base.isAvailable());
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
            .header("User-Agent", "GielinorGuide RuneLite plugin purpose grounding")
            .build();
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    static final class UsesGrounding
    {
        private final WikiSource source;
        private final List<String> linkedPages;

        private UsesGrounding(WikiSource source, List<String> linkedPages)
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
