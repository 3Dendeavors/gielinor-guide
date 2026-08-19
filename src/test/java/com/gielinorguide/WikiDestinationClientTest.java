package com.gielinorguide;

import com.google.gson.Gson;
import net.runelite.api.coords.WorldPoint;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class WikiDestinationClientTest
{
    private final WikiDestinationClient client =
        new WikiDestinationClient(new OkHttpClient(), new Gson());

    @Test
    public void parsesExactWikiPageWithSingleNamedMapPoint()
    {
        VerifiedLocation location = client.parse("Falador", response("Falador",
            "https://oldschool.runescape.wiki/w/Falador",
            "{{Infobox Location|map={{Map|name=Falador|zoom=1|x=3000|y=3360}}}}"));

        assertEquals("Falador", location.getName());
        assertEquals(new WorldPoint(3000, 3360, 0), location.getWorldPoint());
    }

    @Test
    public void parsesPositionalWikiMapCoordinates()
    {
        assertEquals(new WorldPoint(3206, 3416, 0), WikiDestinationClient.singleMapPoint(
            "{{Map|name=Thessalia|3206,3416|mtype=square|r=3}}"));
    }

    @Test
    public void parsesSailingOceanMapCoordinates()
    {
        assertEquals(new WorldPoint(3082, 2878, 0), WikiDestinationClient.singleMapPoint(
            "{{Infobox Location|map={{Ocean map|x=3082|y=2878|zoom=0}}}}"));
    }

    @Test
    public void rejectsPagesWithMultipleDifferentPoints()
    {
        assertNull(WikiDestinationClient.singleMapPoint(
            "{{Map|x=3000|y=3360}} text {{Map|x=3200|y=3400}}"));
    }

    @Test
    public void typoCanSelectOneCloseWikiTitleAndUsesPrimaryInfoboxMap()
    {
        VerifiedLocation location = client.parse("winderdote", response("Wintertodt",
            "https://oldschool.runescape.wiki/w/Wintertodt",
            "{{Infobox Scenery|map={{Map|name=Wintertodt|x=1630|y=3981}}}} " +
                "{{Map|x=1640|y=3911}}"));

        assertEquals("Wintertodt", location.getName());
        assertEquals(new WorldPoint(1630, 3981, 0), location.getWorldPoint());
        assertEquals("winderdote~", WikiDestinationClient.fuzzySearchQuery("winderdote"));
    }

    @Test
    public void extractsVerifiedTransportationSectionWithoutLaterSections()
    {
        String wikiText = "Intro\n==Transportation==\n* Use a [[ring of dueling]] to [[Castle Wars]].\n" +
            "* Walk north-east.\n==Inhabitants==\nThis must not be included.";

        assertEquals("- Use a ring of dueling to Castle Wars. - Walk north-east.",
            WikiDestinationClient.travelSection(wikiText));
    }

    @Test
    public void usesLocationAsTravelGroundingFallback()
    {
        assertEquals("A games necklace teleports directly there.",
            WikiDestinationClient.travelSection(
                "==Location==\nA [[games necklace]] teleports directly there.\n==Drops==\nNo."));
    }

    private static String response(String title, String url, String content)
    {
        return "{\"query\":{\"pages\":[{\"title\":\"" + title +
            "\",\"fullurl\":\"" + url +
            "\",\"revisions\":[{\"slots\":{\"main\":{\"content\":\"" +
            content.replace("\\", "\\\\").replace("\"", "\\\"") +
            "\"}}}]}]}}";
    }
}
