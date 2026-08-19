package com.gielinorguide;

import com.google.gson.Gson;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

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
}
