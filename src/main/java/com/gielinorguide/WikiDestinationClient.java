package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.coords.WorldPoint;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class WikiDestinationClient
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final Pattern X_PARAMETER = Pattern.compile("(?i)(?:^|\\|)\\s*x\\s*=\\s*(\\d{1,5})");
    private static final Pattern Y_PARAMETER = Pattern.compile("(?i)(?:^|\\|)\\s*y\\s*=\\s*(\\d{1,5})");
    private static final Pattern PLANE_PARAMETER = Pattern.compile("(?i)(?:^|\\|)\\s*(?:plane|p)\\s*=\\s*([0-3])");
    private static final Pattern POSITIONAL_COORDINATES = Pattern.compile(
        "(?:^|\\|)\\s*(\\d{4,5})\\s*,\\s*(\\d{4,5})(?=\\s*(?:,|\\||}|$))");
    private static final Pattern PRIMARY_MAP_ASSIGNMENT = Pattern.compile(
        "(?is)\\|\\s*map\\s*=\\s*\\{\\{\\s*(?:ocean\\s+)?map\\b");
    private static final Pattern ENTRANCE_MAP_CUE = Pattern.compile(
        "(?i)\\b(?:entrance|entry|trapdoor)\\b");
    private static final Pattern TRAVEL_SECTION = Pattern.compile(
        "(?ims)^==\\s*(?:transportation|getting there|location)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern WIKI_LINK = Pattern.compile(
        "\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|([^\\]]+))?]]");
    private static final int MAX_TRAVEL_GUIDANCE_LENGTH = 3500;
    private static final int MAX_SOURCE_PAGES = 4;
    private static final int MAX_DESTINATION_CANDIDATES = 8;
    private static final int UNDERGROUND_REGION_Y = 6400;
    private final OkHttpClient httpClient;
    private final Gson gson;
    private final Map<String, VerifiedLocation> verifiedCache = new ConcurrentHashMap<>();
    private volatile Call activeCall;

    public WikiDestinationClient(OkHttpClient httpClient, Gson gson)
    {
        this.httpClient = httpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build();
        this.gson = gson;
    }

    public void resolve(String destinationQuery, Consumer<VerifiedLocation> onSuccess,
        Runnable onUnavailable)
    {
        String cacheKey = normalize(destinationQuery);
        VerifiedLocation cached = verifiedCache.get(cacheKey);
        if (cached != null)
        {
            onSuccess.accept(cached);
            return;
        }
        HttpUrl url = HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("generator", "search")
            .addQueryParameter("gsrsearch", fuzzySearchQuery(destinationQuery))
            .addQueryParameter("gsrnamespace", "0")
            .addQueryParameter("gsrlimit", "5")
            .addQueryParameter("prop", "revisions|info")
            .addQueryParameter("rvprop", "content")
            .addQueryParameter("rvslots", "main")
            .addQueryParameter("inprop", "url")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .build();
        Request request = new Request.Builder().url(url)
            .header("User-Agent", "GielinorGuide RuneLite plugin")
            .build();
        Call call = httpClient.newCall(request);
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                if (!call.isCanceled())
                {
                    onUnavailable.run();
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    VerifiedLocation location = !response.isSuccessful() || body == null
                        ? null : parse(destinationQuery, body.string());
                    if (location == null)
                    {
                        onUnavailable.run();
                    }
                    else
                    {
                        verifiedCache.put(cacheKey, location);
                        onSuccess.accept(location);
                    }
                }
                catch (IOException | RuntimeException exception)
                {
                    onUnavailable.run();
                }
            }
        });
    }

    /**
     * Resolves a place named in a grounded answer by first confirming that the place is linked
     * from one of the supplied Wiki source pages, then requiring that place's own Wiki page to
     * provide a single usable map point. Model text alone is never accepted as a route target.
     */
    public void resolveFromSources(String answer, List<WikiSource> sources,
        Consumer<VerifiedLocation> onSuccess, Runnable onUnavailable)
    {
        List<String> sourcePages = sourcePageTitles(sources);
        if (sourcePages.isEmpty())
        {
            onUnavailable.run();
            return;
        }
        Call call = httpClient.newCall(request(rawPagesUrl(sourcePages)));
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                if (!call.isCanceled())
                {
                    onUnavailable.run();
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    if (!response.isSuccessful() || body == null)
                    {
                        onUnavailable.run();
                        return;
                    }
                    List<String> candidates = destinationCandidates(answer, body.string());
                    if (candidates.isEmpty())
                    {
                        onUnavailable.run();
                        return;
                    }
                    fetchDestinationCandidates(candidates, onSuccess, onUnavailable);
                }
                catch (IOException | RuntimeException exception)
                {
                    onUnavailable.run();
                }
            }
        });
    }

    private void fetchDestinationCandidates(List<String> candidates,
        Consumer<VerifiedLocation> onSuccess, Runnable onUnavailable)
    {
        for (String candidate : candidates)
        {
            VerifiedLocation cached = verifiedCache.get(normalize(candidate));
            if (cached != null)
            {
                onSuccess.accept(cached);
                return;
            }
        }
        Call call = httpClient.newCall(request(rawPagesUrl(candidates)));
        activeCall = call;
        call.enqueue(new Callback()
        {
            @Override
            public void onFailure(Call call, IOException exception)
            {
                if (!call.isCanceled())
                {
                    onUnavailable.run();
                }
            }

            @Override
            public void onResponse(Call call, Response response)
            {
                try (ResponseBody body = response.body())
                {
                    VerifiedLocation location = !response.isSuccessful() || body == null
                        ? null : parseCandidateDestination(candidates, body.string());
                    if (location == null)
                    {
                        onUnavailable.run();
                        return;
                    }
                    for (String candidate : candidates)
                    {
                        if (normalize(candidate).equals(normalize(location.getName())) ||
                            location.getAliases().contains(candidate))
                        {
                            verifiedCache.put(normalize(candidate), location);
                        }
                    }
                    onSuccess.accept(location);
                }
                catch (IOException | RuntimeException exception)
                {
                    onUnavailable.run();
                }
            }
        });
    }

    List<String> destinationCandidates(String answer, String sourceJson)
    {
        JsonObject root = gson.fromJson(sourceJson, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        if (pages == null)
        {
            return Collections.emptyList();
        }
        String normalizedAnswer = normalize(answer);
        Map<String, DestinationCandidate> candidates = new java.util.LinkedHashMap<>();
        for (JsonElement element : pages)
        {
            JsonObject page = element.getAsJsonObject();
            String sourceTitle = string(page, "title");
            Matcher links = WIKI_LINK.matcher(revisionContent(page));
            while (links.find())
            {
                String title = links.group(1).trim();
                String label = links.group(2) == null ? title : links.group(2).trim();
                String mentioned = normalizedAnswer.contains(normalize(label)) ? label : title;
                int position = phraseIndex(normalizedAnswer, normalize(mentioned));
                if (position < 0 || !isUsefulDestinationLink(title, sourceTitle))
                {
                    continue;
                }
                int score = destinationCueScore(normalizedAnswer, position, title);
                String key = normalize(title);
                DestinationCandidate existing = candidates.get(key);
                if (existing == null || score > existing.score)
                {
                    candidates.put(key, new DestinationCandidate(title, score));
                }
            }
        }
        List<DestinationCandidate> ordered = new ArrayList<>(candidates.values());
        ordered.sort((left, right) -> Integer.compare(right.score, left.score));
        List<String> result = new ArrayList<>();
        for (DestinationCandidate candidate : ordered)
        {
            result.add(candidate.title);
            if (result.size() >= MAX_DESTINATION_CANDIDATES)
            {
                break;
            }
        }
        return result;
    }

    VerifiedLocation parseCandidateDestination(List<String> candidates, String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        if (pages == null)
        {
            return null;
        }
        VerifiedLocation best = null;
        int bestPriority = Integer.MIN_VALUE;
        for (int i = 0; i < candidates.size(); i++)
        {
            String candidate = candidates.get(i);
            JsonObject page = selectPage(candidate, pages);
            if (page == null)
            {
                continue;
            }
            String wikiText = revisionContent(page);
            WorldPoint point = singleMapPoint(wikiText);
            String title = string(page, "title");
            String sourceUrl = string(page, "fullurl");
            if (point == null || title.isEmpty() || sourceUrl.isEmpty())
            {
                continue;
            }
            int priority = 1000 - (i * 10);
            if (Pattern.compile("(?is)\\{\\{\\s*Infobox\\s+Location\\b")
                .matcher(wikiText).find())
            {
                priority += 100;
            }
            if (priority <= bestPriority)
            {
                continue;
            }
            String travelGuidance = travelSection(wikiText);
            String guidance = "The recommended place is linked by the supplied OSRS Wiki " +
                "source, and its own Wiki page verifies a map point at " + point.getX() +
                ", " + point.getY() + ", plane " + point.getPlane() + ".";
            if (!travelGuidance.isEmpty())
            {
                guidance += " Wiki travel guidance: " + travelGuidance;
            }
            WorldPoint routePoint = routeMapPoint(wikiText, point);
            if (!routePoint.equals(point))
            {
                guidance += " A separate Wiki entrance map verifies the Shortest Path " +
                    "handoff at " + routePoint.getX() + ", " + routePoint.getY() +
                    ", plane " + routePoint.getPlane() + ".";
            }
            best = new VerifiedLocation("wiki-" + normalize(title).replace(' ', '-'), title,
                Collections.singletonList(candidate), point, routePoint, guidance, sourceUrl);
            bestPriority = priority;
        }
        return best;
    }

    VerifiedLocation parse(String destinationQuery, String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        if (pages == null)
        {
            return null;
        }
        JsonObject selected = selectPage(destinationQuery, pages);
        if (selected == null)
        {
            return null;
        }
        String title = string(selected, "title");
        String sourceUrl = string(selected, "fullurl");
        String wikiText = revisionContent(selected);
        WorldPoint point = singleMapPoint(wikiText);
        if (title.isEmpty() || sourceUrl.isEmpty() || point == null)
        {
            return null;
        }
        String travelGuidance = travelSection(wikiText);
        String guidance = "The OSRS Wiki page supplies a single map coordinate for this destination at " +
            point.getX() + ", " + point.getY() + ", plane " + point.getPlane() + ".";
        if (!travelGuidance.isEmpty())
        {
            guidance += " Wiki travel guidance: " + travelGuidance;
        }
        WorldPoint routePoint = routeMapPoint(wikiText, point);
        if (!routePoint.equals(point))
        {
            guidance += " A separate Wiki entrance map verifies the Shortest Path handoff at " +
                routePoint.getX() + ", " + routePoint.getY() + ", plane " +
                routePoint.getPlane() + ".";
        }
        return new VerifiedLocation("wiki-" + normalize(title).replace(' ', '-'), title,
            Collections.singletonList(destinationQuery), point, routePoint, guidance, sourceUrl);
    }

    private static JsonObject selectPage(String destinationQuery, JsonArray pages)
    {
        String wanted = normalize(destinationQuery);
        JsonObject containedMatch = null;
        JsonObject fuzzyMatch = null;
        int bestDistance = Integer.MAX_VALUE;
        boolean tied = false;
        for (JsonElement element : pages)
        {
            JsonObject page = element.getAsJsonObject();
            String title = normalize(string(page, "title"));
            String baseTitle = title.replaceFirst("\\s*\\([^)]*\\)\\s*$", "");
            if (title.equals(wanted) || baseTitle.equals(wanted))
            {
                return page;
            }
            if (containedMatch == null && (title.contains(wanted) || wanted.contains(title)))
            {
                containedMatch = page;
            }
            int distance = levenshtein(wanted, baseTitle);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                fuzzyMatch = page;
                tied = false;
            }
            else if (distance == bestDistance)
            {
                tied = true;
            }
        }
        if (containedMatch != null)
        {
            return containedMatch;
        }
        int allowedDistance = wanted.length() >= 9 ? 4 : wanted.length() >= 6 ? 2 : 1;
        return !tied && bestDistance <= allowedDistance ? fuzzyMatch : null;
    }

    private static List<String> sourcePageTitles(List<WikiSource> sources)
    {
        Set<String> titles = new LinkedHashSet<>();
        for (WikiSource source : sources)
        {
            HttpUrl url = HttpUrl.parse(source.getUrl());
            if (url == null || !"oldschool.runescape.wiki".equalsIgnoreCase(url.host()))
            {
                continue;
            }
            List<String> segments = url.pathSegments();
            if (segments.size() < 2 || !"w".equals(segments.get(0)))
            {
                continue;
            }
            String title = segments.get(segments.size() - 1).replace('_', ' ').trim();
            if (!title.isEmpty())
            {
                titles.add(title);
            }
            if (titles.size() >= MAX_SOURCE_PAGES)
            {
                break;
            }
        }
        return new ArrayList<>(titles);
    }

    private static boolean isUsefulDestinationLink(String title, String sourceTitle)
    {
        String normalized = normalize(title);
        return !normalized.isEmpty() && !normalized.equals(normalize(sourceTitle)) &&
            !title.contains(":") &&
            !normalized.matches("(?:members|quest points?|melee|magic|ranged|prayer|" +
                "minigame|combat level|old school runescape|update|collection log)");
    }

    private static int destinationCueScore(String answer, int position, String title)
    {
        String prefix = answer.substring(Math.max(0, position - 55), position);
        int score = 0;
        if (prefix.matches(".*\\b(?:in|at|inside|within|near|of)\\s+(?:the\\s+)?$"))
        {
            score += 40;
        }
        else if (prefix.matches(".*\\bto\\s+(?:the\\s+)?$"))
        {
            score += 25;
        }
        if (prefix.matches(".*\\b(?:basement|floor|room|entrance|building|area)\\b.*"))
        {
            score += 30;
        }
        if (normalize(title).matches(".*\\b(?:guild|dungeon|cave|tower|city|village|" +
            "island|camp|arena|lair|mine|temple|castle|palace|house|shop|bank|port|" +
            "ruins|pit|stronghold|outpost)\\b.*"))
        {
            score += 25;
        }
        return score;
    }

    private static int phraseIndex(String text, String phrase)
    {
        if (phrase.isEmpty())
        {
            return -1;
        }
        return (" " + text + " ").indexOf(" " + phrase + " ");
    }

    private static String revisionContent(JsonObject page)
    {
        JsonArray revisions = page.getAsJsonArray("revisions");
        if (revisions == null || revisions.size() == 0)
        {
            return "";
        }
        JsonObject slots = revisions.get(0).getAsJsonObject().getAsJsonObject("slots");
        JsonObject main = slots == null ? null : slots.getAsJsonObject("main");
        return main == null ? "" : string(main, "content");
    }

    static WorldPoint singleMapPoint(String wikiText)
    {
        Matcher primary = PRIMARY_MAP_ASSIGNMENT.matcher(wikiText);
        if (primary.find())
        {
            int templateStart = wikiText.indexOf("{{", primary.start());
            int templateEnd = wikiText.indexOf("}}", templateStart);
            if (templateStart >= 0 && templateEnd > templateStart)
            {
                WorldPoint point = parseMapTemplate(wikiText.substring(templateStart,
                    Math.min(templateEnd + 2, templateStart + 1000)));
                if (point != null)
                {
                    return point;
                }
            }
        }
        Set<WorldPoint> points = new LinkedHashSet<>();
        collectMapPoints(wikiText, "{{Map", points);
        collectMapPoints(wikiText, "{{Ocean map", points);
        return points.size() == 1 ? points.iterator().next() : null;
    }

    private static WorldPoint routeMapPoint(String wikiText, WorldPoint destinationPoint)
    {
        WorldPoint entrance = entranceMapPoint(wikiText);
        if (entrance != null && destinationPoint.getY() >= UNDERGROUND_REGION_Y &&
            entrance.getY() < UNDERGROUND_REGION_Y)
        {
            return entrance;
        }
        return destinationPoint;
    }

    static WorldPoint entranceMapPoint(String wikiText)
    {
        String text = wikiText == null ? "" : wikiText.replaceAll("(?is)<!--.*?-->", " ");
        int start = 0;
        while ((start = nextMapTemplate(text, start)) >= 0)
        {
            int end = text.indexOf("}}", start);
            if (end < 0)
            {
                return null;
            }
            String template = text.substring(start, Math.min(end + 2, start + 1000));
            if (ENTRANCE_MAP_CUE.matcher(template).find())
            {
                WorldPoint point = representativeMapPoint(template);
                if (point != null)
                {
                    return point;
                }
            }
            start = end + 2;
        }
        return null;
    }

    private static WorldPoint representativeMapPoint(String template)
    {
        int plane = 0;
        Integer parsedPlane = matchInt(PLANE_PARAMETER, template);
        if (parsedPlane != null)
        {
            plane = parsedPlane;
        }
        List<WorldPoint> points = new ArrayList<>();
        Matcher positional = POSITIONAL_COORDINATES.matcher(template);
        while (positional.find())
        {
            int x = Integer.parseInt(positional.group(1));
            int y = Integer.parseInt(positional.group(2));
            if (x > 0 && y > 0 && x <= 16383 && y <= 16383)
            {
                points.add(new WorldPoint(x, y, plane));
            }
        }
        if (points.isEmpty())
        {
            return parseMapTemplate(template);
        }
        // Polygon templates use x/y for the viewport center. Keep the handoff on a
        // Wiki-supplied polygon point nearest the mapped feature's center instead.
        double centerX = 0;
        double centerY = 0;
        for (WorldPoint point : points)
        {
            centerX += point.getX();
            centerY += point.getY();
        }
        centerX /= points.size();
        centerY /= points.size();
        WorldPoint nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (WorldPoint point : points)
        {
            double xDistance = point.getX() - centerX;
            double yDistance = point.getY() - centerY;
            double distance = xDistance * xDistance + yDistance * yDistance;
            if (distance < nearestDistance)
            {
                nearest = point;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static int nextMapTemplate(String text, int fromIndex)
    {
        int map = indexOfIgnoreCase(text, "{{Map", fromIndex);
        int ocean = indexOfIgnoreCase(text, "{{Ocean map", fromIndex);
        if (map < 0)
        {
            return ocean;
        }
        if (ocean < 0)
        {
            return map;
        }
        return Math.min(map, ocean);
    }

    static WorldPoint firstMapPoint(String wikiText)
    {
        String text = wikiText == null ? "" : wikiText.replaceAll("(?is)<!--.*?-->", " ");
        int mapStart = indexOfIgnoreCase(text, "{{Map", 0);
        int oceanStart = indexOfIgnoreCase(text, "{{Ocean map", 0);
        int start;
        if (mapStart < 0)
        {
            start = oceanStart;
        }
        else if (oceanStart < 0)
        {
            start = mapStart;
        }
        else
        {
            start = Math.min(mapStart, oceanStart);
        }
        while (start >= 0)
        {
            int end = text.indexOf("}}", start);
            if (end < 0)
            {
                return null;
            }
            WorldPoint point = parseMapTemplate(text.substring(start,
                Math.min(end + 2, start + 1000)));
            if (point != null)
            {
                return point;
            }
            int nextMap = indexOfIgnoreCase(text, "{{Map", end + 2);
            int nextOcean = indexOfIgnoreCase(text, "{{Ocean map", end + 2);
            if (nextMap < 0)
            {
                start = nextOcean;
            }
            else if (nextOcean < 0)
            {
                start = nextMap;
            }
            else
            {
                start = Math.min(nextMap, nextOcean);
            }
        }
        return null;
    }

    static String travelSection(String wikiText)
    {
        Matcher matcher = TRAVEL_SECTION.matcher(wikiText == null ? "" : wikiText);
        if (!matcher.find())
        {
            return "";
        }
        String section = matcher.group(1)
            .replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("(?is)\\{\\{[^{}]{0,500}\\}\\}", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)\\]\\]", "$1")
            .replaceAll("\\[\\[([^\\]]+)\\]\\]", "$1")
            .replace("'''", "")
            .replace("''", "")
            .replaceAll("(?m)^[*#:;]+\\s*", "- ")
            .replaceAll("\\s+", " ")
            .trim();
        return section.length() <= MAX_TRAVEL_GUIDANCE_LENGTH
            ? section : section.substring(0, MAX_TRAVEL_GUIDANCE_LENGTH) + "...";
    }

    private static void collectMapPoints(String wikiText, String templateName,
        Set<WorldPoint> points)
    {
        int start = 0;
        while ((start = indexOfIgnoreCase(wikiText, templateName, start)) >= 0)
        {
            int end = wikiText.indexOf("}}", start);
            if (end < 0)
            {
                break;
            }
            String template = wikiText.substring(start, Math.min(end + 2, start + 1000));
            WorldPoint point = parseMapTemplate(template);
            if (point != null)
            {
                points.add(point);
            }
            start = end + 2;
        }
    }

    static WorldPoint parseMapTemplate(String template)
    {
        Integer x = matchInt(X_PARAMETER, template);
        Integer y = matchInt(Y_PARAMETER, template);
        if (x == null || y == null)
        {
            Matcher positional = POSITIONAL_COORDINATES.matcher(template);
            if (positional.find())
            {
                x = Integer.parseInt(positional.group(1));
                y = Integer.parseInt(positional.group(2));
            }
        }
        Integer plane = matchInt(PLANE_PARAMETER, template);
        int resolvedPlane = plane == null ? 0 : plane;
        if (x == null || y == null || x <= 0 || y <= 0 || x > 16383 || y > 16383)
        {
            return null;
        }
        return new WorldPoint(x, y, resolvedPlane);
    }

    private static Integer matchInt(Pattern pattern, String value)
    {
        Matcher matcher = pattern.matcher(value);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : null;
    }

    private static int indexOfIgnoreCase(String text, String value, int fromIndex)
    {
        return text.toLowerCase(Locale.ENGLISH).indexOf(value.toLowerCase(Locale.ENGLISH), fromIndex);
    }

    private static String string(JsonObject object, String name)
    {
        JsonElement value = object.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'').replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static HttpUrl rawPagesUrl(List<String> titles)
    {
        return HttpUrl.parse(API_URL).newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("titles", String.join("|", titles))
            .addQueryParameter("prop", "revisions|info")
            .addQueryParameter("rvprop", "content")
            .addQueryParameter("rvslots", "main")
            .addQueryParameter("inprop", "url")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .build();
    }

    private static Request request(HttpUrl url)
    {
        return new Request.Builder().url(url)
            .header("User-Agent", "GielinorGuide RuneLite plugin destination grounding")
            .build();
    }

    static String fuzzySearchQuery(String value)
    {
        String[] words = value.trim().split("\\s+");
        StringBuilder query = new StringBuilder();
        for (String word : words)
        {
            if (query.length() > 0)
            {
                query.append(' ');
            }
            query.append(word);
            if (word.replaceAll("[^A-Za-z0-9]", "").length() >= 5)
            {
                query.append('~');
            }
        }
        return query.toString();
    }

    private static int levenshtein(String left, String right)
    {
        int[] previous = new int[right.length() + 1];
        for (int j = 0; j <= right.length(); j++)
        {
            previous[j] = j;
        }
        for (int i = 1; i <= left.length(); i++)
        {
            int[] current = new int[right.length() + 1];
            current[0] = i;
            for (int j = 1; j <= right.length(); j++)
            {
                int replacement = previous[j - 1] +
                    (left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(Math.min(current[j - 1] + 1,
                    previous[j] + 1), replacement);
            }
            previous = current;
        }
        return previous[right.length()];
    }

    private static final class DestinationCandidate
    {
        private final String title;
        private final int score;

        private DestinationCandidate(String title, int score)
        {
            this.title = title;
            this.score = score;
        }
    }

    public void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }
}
