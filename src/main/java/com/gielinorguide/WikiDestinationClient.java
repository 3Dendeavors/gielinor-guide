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
    private static final Pattern TRAVEL_SECTION = Pattern.compile(
        "(?ims)^==\\s*(?:transportation|getting there|location)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final int MAX_TRAVEL_GUIDANCE_LENGTH = 3500;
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
        return new VerifiedLocation("wiki-" + normalize(title).replace(' ', '-'), title,
            Collections.singletonList(destinationQuery), point, guidance, sourceUrl);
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

    public void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }
}
