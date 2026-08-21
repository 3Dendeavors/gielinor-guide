package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class WikiClient
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final int MAX_EXCERPT_LENGTH = 1600;
    private final OkHttpClient httpClient;
    private final Gson gson;
    private final WikiAcquisitionExpander acquisitionExpander;
    private final WikiPurposeExpander purposeExpander;
    private final WikiComparisonExpander comparisonExpander;
    private final WikiQuestRequirementExpander questRequirementExpander;
    private final WikiSlayerTaskExpander slayerTaskExpander;
    private final WikiDiaryExpander diaryExpander;
    private final WikiAccessExpander accessExpander;
    private final Map<String, WikiResult> resultCache = new ConcurrentHashMap<>();
    private volatile Call activeCall;

    public WikiClient(OkHttpClient httpClient, Gson gson)
    {
        this.httpClient = httpClient;
        this.gson = gson;
        this.acquisitionExpander = new WikiAcquisitionExpander(httpClient, gson);
        this.purposeExpander = new WikiPurposeExpander(httpClient, gson);
        this.comparisonExpander = new WikiComparisonExpander(httpClient, gson);
        this.questRequirementExpander = new WikiQuestRequirementExpander(httpClient, gson);
        this.slayerTaskExpander = new WikiSlayerTaskExpander(httpClient, gson);
        this.diaryExpander = new WikiDiaryExpander(httpClient, gson);
        this.accessExpander = new WikiAccessExpander(httpClient, gson);
    }

    public void search(String query, Consumer<WikiResult> callback)
    {
        search(query, false, false, false, callback);
    }

    public void search(String query, boolean expandAcquisition,
        Consumer<WikiResult> callback)
    {
        search(query, expandAcquisition, false, false, callback);
    }

    public void search(String query, boolean expandAcquisition, boolean expandPurpose,
        Consumer<WikiResult> callback)
    {
        search(query, expandAcquisition, expandPurpose, false, callback);
    }

    public void search(String query, boolean expandAcquisition, boolean expandPurpose,
        boolean expandComparison, Consumer<WikiResult> callback)
    {
        search(query, expandAcquisition, expandPurpose, expandComparison, false, callback);
    }

    public void search(String query, boolean expandAcquisition, boolean expandPurpose,
        boolean expandComparison, boolean expandQuestRequirements,
        Consumer<WikiResult> callback)
    {
        search(query, expandAcquisition, expandPurpose, expandComparison,
            expandQuestRequirements, false, callback);
    }

    public void search(String query, boolean expandAcquisition, boolean expandPurpose,
        boolean expandComparison, boolean expandQuestRequirements, boolean expandAccess,
        Consumer<WikiResult> callback)
    {
        String cacheKey = query.toLowerCase(Locale.ENGLISH).replaceAll("\\s+", " ").trim() +
            (expandAcquisition ? "|acquisition" : "|standard") +
            (expandPurpose ? "|purpose" : "") +
            (expandComparison ? "|comparison" : "") +
            (expandQuestRequirements ? "|quest-requirements" : "") +
            (expandAccess ? "|access" : "");
        WikiResult cached = resultCache.get(cacheKey);
        if (cached != null)
        {
            callback.accept(cached);
            return;
        }
        if (WikiQueryPlanner.isCanonicalPageQuery(query))
        {
            fetchExactPage(query, query, cacheKey, expandAcquisition, expandPurpose,
                expandComparison, expandQuestRequirements, expandAccess, true, callback);
            return;
        }

        searchForTitle(query, selectedTitle ->
            fetchExactPage(selectedTitle, query, cacheKey, expandAcquisition,
                expandPurpose, expandComparison, expandQuestRequirements,
                expandAccess, false, callback), callback);
    }

    private void searchForTitle(String query, Consumer<String> onTitle,
        Consumer<WikiResult> callback)
    {
        Request request = request(buildSearchUrl(query));
        Call call = httpClient.newCall(request);
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                if (!call.isCanceled())
                {
                    callback.accept(WikiResult.unavailable());
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    if (!response.isSuccessful() || body == null)
                    {
                        callback.accept(WikiResult.unavailable());
                        return;
                    }
                    String selectedTitle = selectSearchTitle(body.string(), query);
                    if (selectedTitle == null)
                    {
                        callback.accept(new WikiResult(new ArrayList<>(), true));
                        return;
                    }
                    onTitle.accept(selectedTitle);
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(WikiResult.unavailable());
                }
            }
        });
    }

    HttpUrl buildUrl(String query)
    {
        return WikiQueryPlanner.isCanonicalPageQuery(query)
            ? buildExactUrl(query) : buildSearchUrl(query);
    }

    HttpUrl buildExactUrl(String title)
    {
        String pageTitle = WikiQueryPlanner.stripSection(title);
        boolean slayerTaskGuide = title != null &&
            title.toLowerCase(Locale.ENGLISH).startsWith("slayer task/");
        boolean slayerPlanningGuide = "Slayer Master".equals(title) ||
            "Slayer reward point".equals(title) || "Mortimer".equals(title);
        boolean preparationGuide = WikiPageCatalog.isRaidStrategyPage(title);
        boolean trainingGuide = title != null && title.endsWith(" training");
        boolean diaryGuide = WikiQueryPlanner.isAchievementDiaryQuery(title);
        return HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("prop", "extracts|info")
            .addQueryParameter("explaintext", "1")
            // Intro-only extracts often stop before the actionable first
            // section (notably the level 1-30 section of Sailing training).
            // Keep the payload bounded while including that first section.
            .addQueryParameter("exchars",
                trainingGuide ? "7000" :
                    diaryGuide ? "7000" :
                    slayerTaskGuide || slayerPlanningGuide || preparationGuide ? "5200" : "1200")
            .addQueryParameter("inprop", "url")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .addQueryParameter("titles", pageTitle)
            .build();
    }

    private HttpUrl buildSearchUrl(String query)
    {
        return HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("generator", "search")
            .addQueryParameter("gsrsearch", query)
            .addQueryParameter("gsrnamespace", "0")
            .addQueryParameter("gsrlimit", "3")
            .addQueryParameter("prop", "info")
            .addQueryParameter("inprop", "url")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .build();
    }

    String selectSearchTitle(String json, String requestedQuery)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        String bestTitle = null;
        int bestRelevance = -1;
        int bestIndex = Integer.MAX_VALUE;
        if (pages != null)
        {
            for (JsonElement element : pages)
            {
                JsonObject page = element.getAsJsonObject();
                String title = getString(page, "title");
                int score = relevance(title, requestedQuery);
                int index = page.has("index") ? page.get("index").getAsInt() : Integer.MAX_VALUE;
                if (!title.isEmpty() && (score > bestRelevance ||
                    (score == bestRelevance && index < bestIndex)))
                {
                    bestTitle = title;
                    bestRelevance = score;
                    bestIndex = index;
                }
            }
        }
        return bestRelevance >= 30 ? bestTitle : null;
    }

    private void fetchExactPage(String title, String requestedQuery, String cacheKey,
        boolean expandAcquisition, boolean expandPurpose, boolean expandComparison,
        boolean expandQuestRequirements, boolean expandAccess,
        boolean searchIfMissing,
        Consumer<WikiResult> callback)
    {
        Call call = httpClient.newCall(request(buildExactUrl(title)));
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                if (!call.isCanceled())
                {
                    callback.accept(WikiResult.unavailable());
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    if (!response.isSuccessful() || body == null)
                    {
                        callback.accept(WikiResult.unavailable());
                        return;
                    }
                    WikiResult result = parse(body.string(), requestedQuery);
                    // MediaWiki subpage titles are case-sensitive after the slash.
                    // RuneLite task names use display capitalization, so a valid
                    // task such as "Metal Dragons" can miss the canonical Wiki
                    // title "Metal dragons". Canonical queries normally bypass
                    // search; recover once through title search when that exact
                    // lookup returned no page content.
                    if (searchIfMissing && result.getSources().isEmpty())
                    {
                        searchForTitle(requestedQuery, selectedTitle ->
                            fetchExactPage(selectedTitle, requestedQuery, cacheKey,
                                expandAcquisition, expandPurpose, expandComparison,
                                expandQuestRequirements, expandAccess, false, callback),
                            callback);
                        return;
                    }
                    Consumer<WikiResult> finish = finalResult ->
                    {
                        if (finalResult.isAvailable())
                        {
                            resultCache.put(cacheKey, finalResult);
                        }
                        callback.accept(finalResult);
                    };
                    Consumer<WikiResult> afterComparison = expanded ->
                    {
                        Consumer<WikiResult> afterAccess = withAccess ->
                        {
                            if (expandAccess)
                            {
                                accessExpander.expand(withAccess, finish);
                            }
                            else
                            {
                                finish.accept(withAccess);
                            }
                        };
                        Consumer<WikiResult> afterSlayerProgression = withProgression ->
                        {
                            if (expandQuestRequirements)
                            {
                                questRequirementExpander.expand(withProgression, afterAccess);
                            }
                            else
                            {
                                afterAccess.accept(withProgression);
                            }
                        };
                        if (WikiQueryPlanner.isSlayerProgressionQuery(requestedQuery))
                        {
                            questRequirementExpander.expandPage(expanded,
                                "Fallen From Grace",
                                "https://oldschool.runescape.wiki/w/Fallen_From_Grace",
                                afterSlayerProgression);
                        }
                        else
                        {
                            afterSlayerProgression.accept(expanded);
                        }
                    };
                    Consumer<WikiResult> afterPurpose = expanded ->
                    {
                        if (expandComparison)
                        {
                            comparisonExpander.expand(expanded, afterComparison);
                        }
                        else
                        {
                            afterComparison.accept(expanded);
                        }
                    };
                    Consumer<WikiResult> afterAcquisition = expanded ->
                    {
                        if (expandPurpose)
                        {
                            purposeExpander.expand(expanded, afterPurpose);
                        }
                        else
                        {
                            afterPurpose.accept(expanded);
                        }
                    };
                    Consumer<WikiResult> afterDiary = expanded ->
                    {
                        if (expandAcquisition)
                        {
                            acquisitionExpander.expand(expanded, afterAcquisition);
                        }
                        else
                        {
                            afterAcquisition.accept(expanded);
                        }
                    };
                    Consumer<WikiResult> afterSlayer = expanded ->
                    {
                        if (WikiQueryPlanner.isAchievementDiaryQuery(requestedQuery) ||
                            WikiQueryPlanner.isAchievementDiaryQuery(title))
                        {
                            diaryExpander.expand(expanded,
                                WikiQueryPlanner.achievementDiaryTier(requestedQuery),
                                afterDiary);
                        }
                        else
                        {
                            afterDiary.accept(expanded);
                        }
                    };
                    if (title.toLowerCase(Locale.ENGLISH).startsWith("slayer task/") ||
                        requestedQuery.toLowerCase(Locale.ENGLISH).startsWith("slayer task/"))
                    {
                        slayerTaskExpander.expand(result, afterSlayer);
                    }
                    else
                    {
                        afterSlayer.accept(result);
                    }
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(WikiResult.unavailable());
                }
            }
        });
    }

    private static Request request(HttpUrl url)
    {
        return new Request.Builder().url(url)
            .header("User-Agent", "GielinorGuide RuneLite plugin")
            .build();
    }

    WikiResult parse(String json)
    {
        return parse(json, "");
    }

    WikiResult parse(String json, String requestedQuery)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        List<WikiSource> sources = new ArrayList<>();
        if (pages != null)
        {
            for (JsonElement pageElement : pages)
            {
                JsonObject page = pageElement.getAsJsonObject();
                String title = getString(page, "title");
                String url = WikiPageCatalog.addPreferredSectionAnchor(title,
                    getString(page, "fullurl"));
                String excerpt = compact(getString(page, "extract"),
                    expandedExcerptLimit(title));
                if (!title.isEmpty() && !url.isEmpty() && !excerpt.isEmpty())
                {
                    sources.add(new WikiSource(title, url, excerpt));
                }
            }
        }
        sources.sort(Comparator.comparingInt(
            (WikiSource source) -> relevance(source.getTitle(), requestedQuery)).reversed());
        if (!sources.isEmpty() && relevance(sources.get(0).getTitle(), requestedQuery) >= 80)
        {
            int end = 1;
            while (end < sources.size() &&
                relevance(sources.get(end).getTitle(), requestedQuery) >= 60)
            {
                end++;
            }
            sources = new ArrayList<>(sources.subList(0, end));
        }
        return new WikiResult(sources, true);
    }

    public void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
        acquisitionExpander.cancel();
        purposeExpander.cancel();
        comparisonExpander.cancel();
        questRequirementExpander.cancel();
        slayerTaskExpander.cancel();
        diaryExpander.cancel();
        accessExpander.cancel();
    }

    private static String getString(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static String compact(String text, int maxLength)
    {
        String compact = text.replaceAll("\\s+", " ").trim();
        if (compact.length() <= maxLength)
        {
            return compact;
        }
        return compact.substring(0, maxLength) + "...";
    }

    private static int expandedExcerptLimit(String title)
    {
        String normalized = title == null ? "" : title.toLowerCase(Locale.ENGLISH);
        if (normalized.startsWith("slayer task/") ||
            "slayer master".equals(normalized) ||
            "slayer reward point".equals(normalized) ||
            "mortimer".equals(normalized) || WikiPageCatalog.isRaidStrategyPage(title) ||
            WikiQueryPlanner.isAchievementDiaryQuery(title))
        {
            return 5200;
        }
        if (normalized.endsWith(" training"))
        {
            return 7000;
        }
        return MAX_EXCERPT_LENGTH;
    }

    private static int relevance(String title, String query)
    {
        String normalizedTitle = normalize(title);
        String normalizedQuery = normalize(query);
        if (normalizedTitle.isEmpty() || normalizedQuery.isEmpty())
        {
            return 0;
        }
        if (normalizedTitle.equals(normalizedQuery))
        {
            return 100;
        }
        String baseTitle = normalizedTitle.replaceFirst("\\s+[^ ]+$", "");
        if (baseTitle.equals(normalizedQuery))
        {
            return 90;
        }
        if (normalizedTitle.contains(normalizedQuery) || normalizedQuery.contains(normalizedTitle))
        {
            return 80;
        }
        int matched = 0;
        String[] queryWords = normalizedQuery.split(" ");
        for (String word : queryWords)
        {
            if (word.length() >= 3 && containsWord(normalizedTitle, word))
            {
                matched++;
            }
        }
        return queryWords.length == 0 ? 0 : matched * 60 / queryWords.length;
    }

    private static boolean containsWord(String value, String word)
    {
        return (" " + value + " ").contains(" " + word + " ");
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
