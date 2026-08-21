package com.gielinorguide;

import com.google.gson.Gson;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WikiClientTest
{
    private final WikiClient client = new WikiClient(new OkHttpClient(), new Gson());

    @Test
    public void exactPageRemovesUnrelatedSearchNoise()
    {
        String json = "{\"query\":{\"pages\":[" +
            page("Members", "Members-only content") + "," +
            page("Sailing training", "Complete Pandemonium, then start with sea charting.") + "," +
            page("Money making guide", "Ways to earn coins") + "]}}";

        WikiResult result = client.parse(json, "Sailing training");

        assertEquals(1, result.getSources().size());
        assertEquals("Sailing training", result.getSources().get(0).getTitle());
    }

    @Test
    public void redirectsRetainCanonicalPageAcrossContentTypes()
    {
        assertResolvedTitle("Slayer task/Earth Warriors", "Earth warrior");
        assertResolvedTitle("bofa", "Bow of faerdhinen");
        assertResolvedTitle("mm2", "Monkey Madness II");
    }

    @Test
    public void diaryTierUsesCanonicalPageAndExpandedGrounding()
    {
        okhttp3.HttpUrl url = client.buildUrl("Varrock Diary#Hard");

        assertEquals("Varrock Diary", url.queryParameter("titles"));
        assertEquals("7000", url.queryParameter("exchars"));
        assertNull(url.queryParameter("generator"));
    }

    @Test
    public void canonicalPageBypassesFuzzySearch()
    {
        okhttp3.HttpUrl url = client.buildUrl("Soulreaper axe");
        assertEquals("Soulreaper axe", url.queryParameter("titles"));
        assertNull(url.queryParameter("generator"));
    }

    @Test
    public void slayerTaskGuideUsesExactPageAndExpandedExcerpt()
    {
        okhttp3.HttpUrl url = client.buildUrl("Slayer task/Aberrant spectres");
        assertEquals("Slayer task/Aberrant spectres", url.queryParameter("titles"));
        assertEquals("5200", url.queryParameter("exchars"));
        assertNull(url.queryParameter("generator"));
    }

    @Test
    public void missingCanonicalSubpageFallsBackToWikiTitleSearch() throws Exception
    {
        List<String> requests = new CopyOnWriteArrayList<>();
        OkHttpClient httpClient = new OkHttpClient.Builder().addInterceptor(chain ->
        {
            String generator = chain.request().url().queryParameter("generator");
            String title = chain.request().url().queryParameter("titles");
            String prop = chain.request().url().queryParameter("prop");
            requests.add(generator == null ? title + "|" + prop : "search");
            String json;
            if ("search".equals(generator))
            {
                json = "{\"query\":{\"pages\":[{\"index\":1," +
                    "\"title\":\"Slayer task/Metal dragons\"}]}}";
            }
            else if ("revisions".equals(prop))
            {
                json = "{\"query\":{\"pages\":[{" +
                    "\"title\":\"Slayer task/Metal dragons\"," +
                    "\"revisions\":[{\"slots\":{\"main\":{\"content\":" +
                    "\"{{Infobox Slayer\\n|name = Metal dragons\\n}}\\n" +
                    "Metal dragons are found in Brimhaven Dungeon.\\n" +
                    "==Slayer Unlocks==\\nUnlocks\"}}}]}]}}";
            }
            else if ("Slayer task/Metal Dragons".equals(title))
            {
                json = "{\"query\":{\"pages\":[{\"title\":" +
                    "\"Slayer task/Metal Dragons\",\"missing\":true}]}}";
            }
            else
            {
                json = "{\"query\":{\"pages\":[" +
                    page("Slayer task/Metal dragons",
                        "Metal dragons are found in Brimhaven Dungeon.") + "]}}";
            }
            return new Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(ResponseBody.create(MediaType.parse("application/json"), json))
                .build();
        }).build();
        WikiClient fallbackClient = new WikiClient(httpClient, new Gson());
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> result = new AtomicReference<>();

        fallbackClient.search("Slayer task/Metal Dragons", value ->
        {
            result.set(value);
            done.countDown();
        });

        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals("Slayer task/Metal dragons",
            result.get().getPrimarySource().getTitle());
        assertTrue(result.get().asGroundingText().contains("Brimhaven Dungeon"));
        assertTrue(requests.contains("Slayer task/Metal Dragons|extracts|info"));
        assertTrue(requests.contains("search"));
        assertTrue(requests.contains("Slayer task/Metal dragons|extracts|info"));
    }

    @Test
    public void slayerPlanningPagesUseExactExpandedExcerpts()
    {
        okhttp3.HttpUrl masters = client.buildUrl("Slayer Master");
        assertEquals("Slayer Master", masters.queryParameter("titles"));
        assertEquals("5200", masters.queryParameter("exchars"));
        assertNull(masters.queryParameter("generator"));

        okhttp3.HttpUrl points = client.buildUrl("Slayer reward point");
        assertEquals("Slayer reward point", points.queryParameter("titles"));
        assertEquals("5200", points.queryParameter("exchars"));
        assertNull(points.queryParameter("generator"));

        okhttp3.HttpUrl mortimer = client.buildUrl("Mortimer");
        assertEquals("Mortimer", mortimer.queryParameter("titles"));
        assertEquals("5200", mortimer.queryParameter("exchars"));
        assertNull(mortimer.queryParameter("generator"));
    }

    @Test
    public void raidPreparationPagesUseExpandedStrategyEvidence()
    {
        okhttp3.HttpUrl url = client.buildUrl("Chambers of Xeric/Strategies");
        assertEquals("Chambers of Xeric/Strategies", url.queryParameter("titles"));
        assertEquals("5200", url.queryParameter("exchars"));
        assertNull(url.queryParameter("generator"));

        String longExcerpt = String.join("", java.util.Collections.nCopies(2200, "x"));
        WikiResult result = client.parse("{\"query\":{\"pages\":[" +
            page("Chambers of Xeric/Strategies", longExcerpt) + "]}}",
            "Chambers of Xeric/Strategies");
        assertEquals(2200, result.getSources().get(0).getExcerpt().length());
    }

    @Test
    public void skillTrainingPagesRetainNearbyLevelBands()
    {
        okhttp3.HttpUrl url = client.buildUrl("Crafting training");
        assertEquals("Crafting training", url.queryParameter("titles"));
        assertEquals("7000", url.queryParameter("exchars"));

        String longExcerpt = String.join("", java.util.Collections.nCopies(5000, "x"));
        WikiResult result = client.parse("{\"query\":{\"pages\":[" +
            page("Crafting training", longExcerpt) + "]}}", "Crafting training");
        assertEquals(5000, result.getSources().get(0).getExcerpt().length());
    }

    @Test
    public void slayerSourcesLinkToActionableSections()
    {
        WikiResult points = client.parse("{\"query\":{\"pages\":[" +
            page("Slayer reward point", "Point boosting guidance") + "]}}",
            "Slayer reward point");
        assertTrue(points.getSources().get(0).getUrl().endsWith("#Obtaining_points"));

        WikiResult helmet = client.parse("{\"query\":{\"pages\":[" +
            page("Slayer helmet", "Creation requirements") + "]}}", "Slayer helmet");
        assertTrue(helmet.getSources().get(0).getUrl().endsWith("#Creation"));
    }

    @Test
    public void openQuestionStillUsesSearch()
    {
        okhttp3.HttpUrl url = client.buildUrl("what does Protect from Magic do?");
        assertEquals("search", url.queryParameter("generator"));
        assertEquals("what does Protect from Magic do?", url.queryParameter("gsrsearch"));
        assertNull(url.queryParameter("exchars"));
    }

    @Test
    public void fuzzySearchSelectsTitleBeforeFetchingExtract()
    {
        String json = "{\"query\":{\"pages\":[" +
            "{\"index\":3,\"title\":\"Demonic Pacts League/Areas/Varlamore\"}," +
            "{\"index\":2,\"title\":\"Soulreaper axe\"}," +
            "{\"index\":1,\"title\":\"Slash weapons\"}]}}";
        assertEquals("Soulreaper axe", client.selectSearchTitle(json, "Soulreaper axe"));
        assertEquals("Soulreaper axe", client.buildExactUrl("Soulreaper axe")
            .queryParameter("titles"));
    }

    @Test
    public void rejectsUnrelatedLeaguePageForNamedMainGameItem()
    {
        String onlyLeagueResult = "{\"query\":{\"pages\":[" +
            "{\"index\":1,\"title\":\"Demonic Pacts League/Areas/Varlamore\"}]}}";
        assertNull(client.selectSearchTitle(onlyLeagueResult, "trident of the swamp"));

        String withItemPage = "{\"query\":{\"pages\":[" +
            "{\"index\":1,\"title\":\"Demonic Pacts League/Areas/Varlamore\"}," +
            "{\"index\":2,\"title\":\"Trident of the swamp\"}]}}";
        assertEquals("Trident of the swamp",
            client.selectSearchTitle(withItemPage, "trident of the swamp"));
    }

    @Test
    public void soulreaperSourceLinksToCreationSection()
    {
        String json = "{\"query\":{\"pages\":[" +
            page("Soulreaper axe", "Four components and blood runes") + "]}}";
        WikiResult result = client.parse(json, "Soulreaper axe");
        assertEquals("https://oldschool.runescape.wiki/w/Soulreaper_axe#Creation",
            result.getSources().get(0).getUrl());
    }

    private static String page(String title, String extract)
    {
        return "{\"title\":\"" + title + "\",\"fullurl\":\"https://oldschool.runescape.wiki/w/" +
            title.replace(" ", "_") + "\",\"extract\":\"" + extract + "\"}";
    }

    private void assertResolvedTitle(String requestedTitle, String resolvedTitle)
    {
        WikiResult result = client.parse("{\"query\":{\"pages\":[" +
            page(resolvedTitle, "Canonical page content") + "]}}", requestedTitle);

        assertEquals(resolvedTitle, result.getPrimarySource().getTitle());
    }
}
