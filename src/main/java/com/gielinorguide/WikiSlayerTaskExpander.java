package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

/** Adds verified combat and location-comparison sections from a Slayer task page. */
final class WikiSlayerTaskExpander
{
    private static final String API_URL = "https://oldschool.runescape.wiki/api.php";
    private static final int MAX_RELATED_PAGES = 6;
    private static final Pattern SECTION = Pattern.compile(
        "(?ims)^==\\s*(Location Comparisons?|Locations|Safespots)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern MONSTER_VARIANTS = Pattern.compile(
        "(?ims)^==\\s*Monster variants\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern STRENGTHS = Pattern.compile(
        "(?ims)^==\\s*Strengths and weaknesses\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern TRANSPORTATION = Pattern.compile(
        "(?ims)^==\\s*(?:Transportation|Getting there)\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern LAYOUT = Pattern.compile(
        "(?ims)^==\\s*Layout\\s*==\\s*(.*?)(?=^==[^=].*?==\\s*$|\\z)");
    private static final Pattern WIKI_LINK = Pattern.compile(
        "\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|[^\\]]*)?]]");
    private static final Pattern RECOMMENDED_TARGET_LINK = Pattern.compile(
        "(?is)recommended to (?:kill|fight|attack)\\s+(?:an?\\s+)?" +
            "\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|[^\\]]*)?]]");
    private static final Pattern ALTERNATIVE_LOCATION_LINK = Pattern.compile(
        "(?is)(?:the\\s+)?\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|[^\\]]*)?]]" +
            "\\s+is\\s+(?:an?\\s+)?(?:second\\s+)?alternative");
    private static final Pattern TABLE_LOCATION = Pattern.compile(
        "(?m)^\\|\\s*\\[\\[([^|#\\]]+)(?:#[^|\\]]*)?(?:\\|([^\\]]+))?]]\\s*([^\\r\\n]*)");
    private static final Pattern INFOBOX_FIELD = Pattern.compile(
        "(?im)^\\|\\s*(attack style|elementalweaknesstype|elementalweaknesspercent|" +
            "max hit|attributes|slaylvl|def|mage|dstab|dslash|dcrush|dmagic|" +
            "dlight|dstandard|dheavy)(?:[0-9]+)?\\s*=\\s*(.+)$");
    private static final Pattern MONSTER_PAGE = Pattern.compile(
        "(?is)\\{\\{\\s*Infobox\\s+Monster\\b");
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
                    String wikiText = revisionContent(body.string());
                    WikiSource detail = parse(primary.getTitle(), primary.getUrl(), wikiText);
                    WikiResult expanded = merge(base, detail,
                        objectiveLocations(primary.getUrl(), wikiText));
                    List<String> relatedPages = relatedPages(wikiText);
                    if (relatedPages.isEmpty())
                    {
                        callback.accept(expanded);
                    }
                    else
                    {
                        fetchRelatedPages(expanded, relatedPages, callback);
                    }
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
            String introduction = afterNamedTemplate(
                text.substring(0, firstSection), "Infobox Slayer");
            details.append("Verified task combat guidance:\n")
                .append(plain(introduction));
        }
        else
        {
            WikiSource monster = parseMonsterPage(title, sourceUrl, text);
            if (monster != null)
            {
                details.append(monster.getExcerpt());
            }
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
        Matcher variants = MONSTER_VARIANTS.matcher(text);
        if (variants.find())
        {
            String sectionText = plain(variants.group(1));
            if (!sectionText.isEmpty())
            {
                details.append("\nVerified monster variants:\n").append(sectionText);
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

    List<String> relatedPages(String wikiText)
    {
        String text = wikiText == null ? "" : wikiText;
        Set<String> pages = new LinkedHashSet<>();
        int firstHeading = text.indexOf("==");
        String introduction = afterNamedTemplate(
            firstHeading < 0 ? text : text.substring(0, firstHeading), "Infobox Slayer");
        Matcher recommendedTarget = RECOMMENDED_TARGET_LINK.matcher(introduction);
        if (recommendedTarget.find() && isUsefulRelatedPage(recommendedTarget.group(1).trim()))
        {
            pages.add(recommendedTarget.group(1).trim());
        }
        Matcher alternativeLocation = ALTERNATIVE_LOCATION_LINK.matcher(introduction);
        while (alternativeLocation.find() && pages.size() < MAX_RELATED_PAGES)
        {
            String page = alternativeLocation.group(1).trim();
            if (isUsefulRelatedPage(page))
            {
                pages.add(page);
            }
        }
        Matcher monsterLinks = WIKI_LINK.matcher(introduction);
        while (monsterLinks.find())
        {
            String page = monsterLinks.group(1).trim();
            if (isUsefulRelatedPage(page))
            {
                pages.add(page);
                break;
            }
        }

        Matcher sections = SECTION.matcher(text);
        while (sections.find() && pages.size() < MAX_RELATED_PAGES)
        {
            if (!sections.group(1).toLowerCase(Locale.ENGLISH)
                    .startsWith("location comparison") &&
                !"Locations".equalsIgnoreCase(sections.group(1)))
            {
                continue;
            }
            Matcher locations = TABLE_LOCATION.matcher(sections.group(2));
            while (locations.find() && pages.size() < MAX_RELATED_PAGES)
            {
                String page = locations.group(1).trim();
                if (isUsefulRelatedPage(page))
                {
                    pages.add(page);
                }
            }
        }
        return new ArrayList<>(pages);
    }

    WikiSource parseMonsterPage(String title, String sourceUrl, String wikiText)
    {
        String text = wikiText == null ? "" : wikiText;
        StringBuilder excerpt = new StringBuilder("Verified monster combat details:\n");
        Matcher fields = INFOBOX_FIELD.matcher(text);
        while (fields.find())
        {
            excerpt.append("- ").append(fieldLabel(fields.group(1))).append(": ")
                .append(plain(fields.group(2))).append('\n');
        }
        int firstHeading = text.indexOf("==");
        String introduction = afterNamedTemplate(
            firstHeading < 0 ? text : text.substring(0, firstHeading),
            "Infobox Monster");
        String overview = plain(introduction);
        if (!overview.isEmpty())
        {
            excerpt.append("Verified monster overview:\n").append(overview).append('\n');
        }
        Matcher strengths = STRENGTHS.matcher(text);
        if (strengths.find())
        {
            excerpt.append("Verified strengths, weaknesses, and combat setup:\n")
                .append(plain(strengths.group(1)));
        }
        String result = excerpt.toString().trim();
        if (result.equals("Verified monster combat details:"))
        {
            return null;
        }
        return new WikiSource(title + " - Combat details",
            sourceUrl.replaceFirst("#.*$", "") + "#Strengths_and_weaknesses",
            truncate(result, 5000));
    }

    WikiSource parseLocationPage(String title, String sourceUrl, String wikiText)
    {
        String text = wikiText == null ? "" : wikiText;
        int firstHeading = text.indexOf("==");
        String introduction = firstHeading < 0 ? text : text.substring(0, firstHeading);
        Matcher transport = TRANSPORTATION.matcher(text);
        StringBuilder excerpt = new StringBuilder("Verified location and route guidance:\n")
            .append(plain(introduction));
        if (transport.find())
        {
            excerpt.append("\nVerified transportation options:\n")
                .append(plain(transport.group(1)));
        }
        Matcher layout = LAYOUT.matcher(text);
        if (layout.find())
        {
            excerpt.append("\nVerified interior layout and access hazards:\n")
                .append(plain(layout.group(1)));
        }
        String result = excerpt.toString().trim();
        if (result.equals("Verified location and route guidance:"))
        {
            return null;
        }
        return new WikiSource(title + " - Getting there", sourceUrl,
            truncate(result, 4500));
    }

    List<VerifiedLocation> objectiveLocations(String sourceUrl, String wikiText)
    {
        String text = wikiText == null ? "" : wikiText;
        Matcher sections = SECTION.matcher(text);
        Map<String, VerifiedLocation> objectives = new LinkedHashMap<>();
        while (sections.find())
        {
            String sectionName = sections.group(1);
            if (!sectionName.toLowerCase(Locale.ENGLISH)
                    .startsWith("location comparison") &&
                !"Locations".equalsIgnoreCase(sectionName))
            {
                continue;
            }
            for (String row : sections.group(2).split("(?m)^\\|-\\s*$"))
            {
                Matcher location = TABLE_LOCATION.matcher(row);
                Matcher map = MAP_TEMPLATE.matcher(row);
                if (!location.find() || !map.find())
                {
                    continue;
                }
                String baseName = location.group(1).trim();
                String displayName = location.group(2) == null ||
                    location.group(2).trim().isEmpty()
                    ? baseName : location.group(2).trim();
                String qualifier = location.group(3) == null
                    ? "" : location.group(3).trim();
                String name = qualifier.matches("\\([^)]{1,80}\\)")
                    ? displayName + " " + qualifier : displayName;
                WorldPoint point = WikiDestinationClient.parseMapTemplate(map.group());
                if (name.isEmpty() || point == null)
                {
                    continue;
                }
                String id = destinationId(name);
                List<String> aliases = new ArrayList<>(Collections.singletonList(baseName));
                if (!displayName.equals(baseName))
                {
                    aliases.add(displayName);
                }
                if (name.toLowerCase(Locale.ENGLISH).contains(" cave"))
                {
                    aliases.add(name.replaceAll("(?i) cave", " Dungeon"));
                }
                else if (name.toLowerCase(Locale.ENGLISH).contains(" dungeon"))
                {
                    aliases.add(name.replaceAll("(?i) dungeon", " Cave"));
                }
                String guidance = "The OSRS Wiki task location table verifies an interior " +
                    "monster spawn at " + point.getX() + ", " + point.getY() +
                    ", plane " + point.getPlane() + ". Use this as the final objective; " +
                    "the location entrance is only an access step.";
                objectives.put(id, new VerifiedLocation(id, name, aliases, point,
                    guidance, sourceUrl.replaceFirst("#.*$", "") + "#" +
                        sectionName.replace(' ', '_')));
            }
        }
        return new ArrayList<>(objectives.values());
    }

    void cancel()
    {
        Call call = activeCall;
        if (call != null)
        {
            call.cancel();
        }
    }

    private void fetchRelatedPages(WikiResult base, List<String> pages,
        Consumer<WikiResult> callback)
    {
        Call call = httpClient.newCall(request(rawPagesUrl(pages)));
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
                    String json = body.string();
                    callback.accept(merge(applyRouteTargets(base, json),
                        relatedSources(json)));
                }
                catch (IOException | RuntimeException exception)
                {
                    callback.accept(base);
                }
            }
        });
    }

    List<WikiSource> relatedSources(String json)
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
            String text = revisionContent(page);
            WikiSource source = MONSTER_PAGE.matcher(text).find()
                ? parseMonsterPage(title, url, text)
                : parseLocationPage(title, url, text);
            if (source != null)
            {
                sources.add(source);
            }
        }
        return sources;
    }

    WikiResult applyRouteTargets(WikiResult base, String json)
    {
        JsonObject root = gson.fromJson(json, JsonObject.class);
        JsonObject query = root == null ? null : root.getAsJsonObject("query");
        JsonArray pages = query == null ? null : query.getAsJsonArray("pages");
        if (pages == null || base.getDestinations().isEmpty())
        {
            return base;
        }
        Map<String, WorldPoint> routePoints = new LinkedHashMap<>();
        for (JsonElement element : pages)
        {
            JsonObject page = element.getAsJsonObject();
            String text = revisionContent(page);
            if (MONSTER_PAGE.matcher(text).find())
            {
                continue;
            }
            String title = string(page, "title");
            WorldPoint routePoint = WikiDestinationClient.firstMapPoint(text);
            if (!title.isEmpty() && routePoint != null)
            {
                routePoints.put(normalizeTitle(title), routePoint);
            }
        }
        if (routePoints.isEmpty())
        {
            return base;
        }
        List<VerifiedLocation> destinations = new ArrayList<>();
        for (VerifiedLocation destination : base.getDestinations())
        {
            WorldPoint routePoint = null;
            String destinationName = normalizeTitle(destination.getName());
            for (Map.Entry<String, WorldPoint> entry : routePoints.entrySet())
            {
                if (destinationName.equals(entry.getKey()) ||
                    destinationName.startsWith(entry.getKey() + " "))
                {
                    routePoint = entry.getValue();
                    break;
                }
                for (String alias : destination.getAliases())
                {
                    if (normalizeTitle(alias).equals(entry.getKey()))
                    {
                        routePoint = entry.getValue();
                        break;
                    }
                }
                if (routePoint != null)
                {
                    break;
                }
            }
            destinations.add(routePoint == null ? destination :
                destination.withRouteWorldPoint(routePoint));
        }
        return new WikiResult(base.getSources(), base.isAvailable(), destinations);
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
        return revisionContent(pages.get(0).getAsJsonObject());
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

    private static String plain(String wikiText)
    {
        String text = MAP_TEMPLATE.matcher(wikiText).replaceAll(" ")
            .replaceAll("(?i)\\{\\{\\s*Yes\\s*}}", "Yes")
            .replaceAll("(?i)\\{\\{\\s*No\\s*}}", "No")
            .replaceAll("(?i)\\{\\{\\s*Fairycode\\s*\\|\\s*([a-z]{3})[^}]*}}", "$1")
            .replaceAll("(?i)\\{\\{\\s*SCP\\s*\\|\\s*([^|}]+)\\s*\\|\\s*" +
                "([0-9]+)[^}]*}}", "$2 $1")
            .replaceAll("(?i)\\{\\{\\s*SCP\\s*\\|\\s*([^|}]+)\\s*}}", "$1")
            .replaceAll("(?is)\\[\\[File:[^]]+]]", " ")
            .replaceAll("\\[\\[[^|\\]]+\\|([^\\]]+)]]", "$1")
            .replaceAll("\\[\\[([^#|\\]]+)(?:#[^|\\]]*)?]]", "$1")
            .replaceAll("(?is)<ref\\b[^>]*>.*?</ref>|<ref\\b[^>]*/>", " ")
            .replaceAll("(?is)<[^>]+>", " ")
            .replaceAll("(?i)\\{\\{\\s*FloorNumber\\s*\\|\\s*uk\\s*=\\s*([0-9]+)[^}]*}}", "$1st floor")
            .replace("'''", "").replace("''", "")
            .replaceAll("(?m)^\\{\\|.*$|^\\|}.*$|^\\|-.*$", "")
            .replaceAll("(?m)^!+\\s*", "")
            .replaceAll("(?m)^\\|+\\s*", "- ")
            .replaceAll("(?m)^\\*+\\s*", "  - ")
            .replaceAll("[ \\t]+", " ")
            .replaceAll(" *\\r?\\n *", "\n")
            .replaceAll("\\n{2,}", "\n").trim();
        String previous;
        do
        {
            previous = text;
            text = text.replaceAll("(?is)\\{\\{[^{}]{0,2000}}}", " ");
        }
        while (!text.equals(previous));
        return text.replaceAll("[ \\t]+", " ")
            .replaceAll(" *\\r?\\n *", "\n")
            .replaceAll("\\n{2,}", "\n").trim();
    }

    private static WikiResult merge(WikiResult base, WikiSource addition,
        List<VerifiedLocation> destinations)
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
        Map<String, VerifiedLocation> mergedDestinations = new LinkedHashMap<>();
        for (VerifiedLocation destination : base.getDestinations())
        {
            mergedDestinations.put(destination.getId(), destination);
        }
        for (VerifiedLocation destination : destinations)
        {
            mergedDestinations.put(destination.getId(), destination);
        }
        return new WikiResult(new ArrayList<>(sources.values()), base.isAvailable(),
            new ArrayList<>(mergedDestinations.values()));
    }

    private static WikiResult merge(WikiResult base, List<WikiSource> additions)
    {
        Map<String, WikiSource> sources = new LinkedHashMap<>();
        for (WikiSource source : base.getSources())
        {
            sources.put(source.getUrl(), source);
        }
        for (WikiSource addition : additions)
        {
            sources.put(addition.getUrl(), addition);
        }
        return new WikiResult(new ArrayList<>(sources.values()), base.isAvailable(),
            base.getDestinations());
    }

    private static String destinationId(String title)
    {
        return title.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-|-$", "");
    }

    private static String normalizeTitle(String title)
    {
        return title == null ? "" : title.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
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

    private static String afterNamedTemplate(String text, String templateName)
    {
        String lower = text.toLowerCase();
        int start = lower.indexOf("{{" + templateName.toLowerCase());
        if (start < 0)
        {
            return text;
        }
        int depth = 0;
        for (int i = start; i + 1 < text.length(); i++)
        {
            String pair = text.substring(i, i + 2);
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
                    return text.substring(i + 1);
                }
            }
        }
        return text;
    }

    private static boolean isUsefulRelatedPage(String page)
    {
        String lower = page.toLowerCase();
        return !page.isEmpty() && !lower.startsWith("file:") &&
            !lower.equals("slayer task") && !lower.equals("slayer") &&
            !lower.equals("slayer monsters");
    }

    private static String fieldLabel(String field)
    {
        String normalized = field.toLowerCase();
        if ("elementalweaknesstype".equals(normalized))
        {
            return "elemental weakness";
        }
        if ("elementalweaknesspercent".equals(normalized))
        {
            return "elemental weakness bonus";
        }
        if ("slaylvl".equals(normalized))
        {
            return "Slayer level";
        }
        if ("def".equals(normalized))
        {
            return "Defence level";
        }
        if ("mage".equals(normalized))
        {
            return "Magic level";
        }
        if ("dstab".equals(normalized))
        {
            return "stab defence";
        }
        if ("dslash".equals(normalized))
        {
            return "slash defence";
        }
        if ("dcrush".equals(normalized))
        {
            return "crush defence";
        }
        if ("dmagic".equals(normalized))
        {
            return "magic defence";
        }
        if ("dlight".equals(normalized))
        {
            return "light ranged defence";
        }
        if ("dstandard".equals(normalized))
        {
            return "standard ranged defence";
        }
        if ("dheavy".equals(normalized))
        {
            return "heavy ranged defence";
        }
        return normalized;
    }

    private static String truncate(String text, int limit)
    {
        return text.length() <= limit ? text : text.substring(0, limit) + "...";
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
