package com.gielinorguide;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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
    public void selectsFirstUsableEntrancePointAndIgnoresCommentedMaps()
    {
        assertEquals(new WorldPoint(2744, 3155, 0),
            WikiDestinationClient.firstMapPoint(
                "<!--{{Map|2661,9453}}--> {{Map|2744,3155|2760,3063}}"));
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

    @Test
    public void discoversGroundedDestinationLinksMentionedInTheAnswer()
    {
        String answer = "Take the scroll to Larxus in the basement of Champions' Guild " +
            "to start the Giant Champion fight.";
        String sourceJson = response("Giant champion scroll",
            "https://oldschool.runescape.wiki/w/Giant_champion_scroll",
            "Bring it to [[Larxus]] in the basement of [[Champions' Guild]]. " +
                "Then fight the [[Giant Champion]].");

        List<String> candidates = client.destinationCandidates(answer, sourceJson);

        assertEquals("Champions' Guild", candidates.get(0));
        assertTrue(candidates.contains("Larxus"));
    }

    @Test
    public void prefersAContainerLocationOverAnNpcWhenBothHaveVerifiedMaps()
    {
        String json = "{\"query\":{\"pages\":[" +
            page("Champions' Guild", "https://oldschool.runescape.wiki/w/Champions%27_Guild",
                "{{Infobox Location|map={{Map|x=3190|y=3366}}}}") + "," +
            page("Larxus", "https://oldschool.runescape.wiki/w/Larxus",
                "{{Infobox NPC|map={{Map|x=3189|y=9758}}}}") + "]}}";

        VerifiedLocation location = client.parseCandidateDestination(
            Arrays.asList("Champions' Guild", "Larxus"), json);

        assertEquals("Champions' Guild", location.getName());
        assertEquals(new WorldPoint(3190, 3366, 0), location.getWorldPoint());
    }

    @Test
    public void routesRustySwordRecommendationToTheHamHideoutEntrance()
    {
        String answer = "Pickpocket H.A.M. members in the H.A.M. Hideout for a rusty sword.";
        String sourceJson = response("Rusty sword",
            "https://oldschool.runescape.wiki/w/Rusty_sword",
            "The easiest way is pickpocketing [[H.A.M. Member]]s (requires 15 " +
                "[[Thieving]], reached by picking the [[H.A.M. Hideout]] trapdoor).");
        List<String> candidates = client.destinationCandidates(answer, sourceJson);
        String destinationJson = response("H.A.M. Hideout",
            "https://oldschool.runescape.wiki/w/H.A.M._Hideout",
            "{{Infobox Location|map={{Map|mtype=focusarea|3137,9663|3199,9663|" +
                "3199,9601|3137,9601|mapID=-1|zoom=2}}}} " +
                "{{Map|caption=The H.A.M. Hideout entrance west of the Lumbridge " +
                "general store|x=3200|y=3235|mtype=polygon|3162,3248|3165,3245|" +
                "3170,3250|3166,3254|3164,3252|3165,3251}}");

        VerifiedLocation location = client.parseCandidateDestination(candidates,
            destinationJson);

        assertEquals("H.A.M. Hideout", location.getName());
        assertEquals(new WorldPoint(3137, 9663, 0), location.getWorldPoint());
        assertEquals(new WorldPoint(3165, 3251, 0), location.getRouteWorldPoint());
    }

    private static String response(String title, String url, String content)
    {
        return "{\"query\":{\"pages\":[" + page(title, url, content) + "]}}";
    }

    private static String page(String title, String url, String content)
    {
        return "{\"title\":\"" + title +
            "\",\"fullurl\":\"" + url +
            "\",\"revisions\":[{\"slots\":{\"main\":{\"content\":\"" +
            content.replace("\\", "\\\\").replace("\"", "\\\"") +
            "\"}}}]}";
    }
}
