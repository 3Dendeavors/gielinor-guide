package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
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

/** Adds the selected Achievement Diary tier's task table to Wiki grounding. */
final class WikiDiaryExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final Pattern SCP = Pattern.compile(
        "(?i)\\{\\{SCP\\|([^|}]+)\\|([^|}]+)[^}]*}}");
    private static final Pattern BOOSTABLE = Pattern.compile(
        "(?i)\\{\\{Boostable\\|([yn])[^}]*}}");
    private final OkHttpClient httpClient;
    private final Gson gson;
    private volatile Call activeCall;

    WikiDiaryExpander(OkHttpClient httpClient, Gson gson)
    {
        this.httpClient = httpClient;
        this.gson = gson;
    }

    void expand(WikiResult base, String tier, Consumer<WikiResult> callback)
    {
        WikiSource primary = base.getPrimarySource();
        if (primary == null || tier == null || tier.isEmpty())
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
                    WikiSource tasks = parse(primary.getTitle(), primary.getUrl(),
                        revisionContent(body.string()), tier);
                    callback.accept(tasks == null ? base : merge(base, tasks));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    WikiSource parse(String title, String sourceUrl, String wikiText, String tier)
    {
        Pattern section = Pattern.compile("(?ims)^==\\s*" + Pattern.quote(tier) +
            "\\s*==\\s*(.*?)(?=^==\\s*(?:Easy|Medium|Hard|Elite)\\s*==|\\z)");
        Matcher matcher = section.matcher(wikiText == null ? "" : wikiText);
        if (!matcher.find())
        {
            return null;
        }
        String selected = matcher.group(1).replaceFirst(
            "(?ims)^===\\s*Rewards\\s*===.*$", "");
        String tasks = taskTable(selected);
        if (tasks.isEmpty())
        {
            return null;
        }
        return new WikiSource(title + " - " + tier + " tasks",
            sourceUrl.replaceFirst("#.*$", "") + "#" + tier,
            "Verified " + title + " " + tier + " task set and requirements:\n" + tasks);
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private static String taskTable(String wikiText)
    {
        StringBuilder result = new StringBuilder();
        for (String rawLine : wikiText.split("\\r?\\n"))
        {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("{|" ) || line.startsWith("|}") ||
                line.startsWith("!") || "|-".equals(line))
            {
                continue;
            }
            if (line.startsWith("|"))
            {
                line = line.substring(1).trim();
            }
            boolean requirement = line.startsWith("*");
            if (requirement)
            {
                line = line.replaceFirst("^\\*+", "- ");
            }
            line = plain(line);
            if (!line.isEmpty())
            {
                result.append(requirement ? "  " : "").append(line).append('\n');
            }
        }
        String value = result.toString().trim();
        return value.length() <= 10000 ? value : value.substring(0, 10000) + "...";
    }

    private static String plain(String value)
    {
        String text = SCP.matcher(value).replaceAll("$1 $2");
        Matcher boost = BOOSTABLE.matcher(text);
        StringBuffer withBoosts = new StringBuffer();
        while (boost.find())
        {
            boost.appendReplacement(withBoosts,
                "n".equalsIgnoreCase(boost.group(1)) ? "(not boostable)" : "(boostable)");
        }
        boost.appendTail(withBoosts);
        text = withBoosts.toString()
            .replaceAll("(?i)\\{\\{\\s*FloorNumber\\s*\\|\\s*uk\\s*=\\s*([0-9]+)[^}]*}}", "$1st floor")
            .replaceAll("(?is)\\[\\[File:[^]]+]]", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)]]", "$1")
            .replaceAll("\\[\\[([^#|\\]]+)(?:#[^|\\]]*)?]]", "$1")
            .replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("(?is)<[^>]+>", " ")
            .replace("'''", "").replace("''", "");
        String previous;
        do
        {
            previous = text;
            text = text.replaceAll("(?is)\\{\\{[^{}]{0,1000}}}", " ");
        }
        while (!text.equals(previous));
        return text.replaceAll("\\s+", " ").trim();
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
        return main == null || !main.has("content") ? "" : main.get("content").getAsString();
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
            .header("User-Agent", "GielinorGuide RuneLite plugin diary grounding")
            .build();
    }
}
