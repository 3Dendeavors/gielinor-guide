package com.gielinorguide;

import com.google.gson.Gson;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WikiSlayerTaskExpanderTest
{
    @Test
    public void extractsCombatAndLocationComparisonWithoutCoordinates()
    {
        String wikiText = "{{Infobox Slayer\n|name = Aberrant spectres\n}}\n" +
            "A [[nose peg]] is required. Use [[Protect from Magic]].\n" +
            "==Slayer Unlocks==\nUnlocks\n" +
            "==Location Comparison==\n{| class=\"wikitable\"\n!Location\n!Cannonable\n!Safespottable\n|-\n" +
            "|[[Stronghold Slayer Cave]]\n|{{Yes}}\n|{{No}}\n" +
            "|{{Map|2443,9785,title:Aberrant spectre}}\n|}\n" +
            "==Safespots==\n* Use the wall at the [[Slayer Tower]].\n";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("Slayer task/Aberrant spectres",
            "https://oldschool.runescape.wiki/w/Slayer_task/Aberrant_spectres", wikiText);

        assertTrue(source.getExcerpt().contains("nose peg"));
        assertTrue(source.getExcerpt().contains("Cannonable"));
        assertTrue(source.getExcerpt().contains("Stronghold Slayer Cave"));
        assertTrue(source.getExcerpt().contains("Slayer Tower"));
        assertFalse(source.getExcerpt().contains("2443"));
        assertFalse(source.getExcerpt().contains("9785"));
    }

    @Test
    public void extractsInteriorObjectivesFromEachLocationRow()
    {
        String wikiText = "==Location Comparison==\n{| class=\"wikitable\"\n" +
            "!Location\n!Maplink\n|-\n|[[Slayer Tower]]\n" +
            "|{{Map|plane=1|type=maplink|3413,3550,title:Aberrant spectre" +
            "|3424,3551,title:Aberrant spectre}}\n|-\n" +
            "|[[Stronghold Slayer Cave]]\n" +
            "|{{Map|mapID=19|plane=0|type=maplink|2443,9785,title:Aberrant spectre}}\n|}";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        List<VerifiedLocation> objectives = expander.objectiveLocations(
            "https://oldschool.runescape.wiki/w/Slayer_task/Aberrant_spectres", wikiText);

        assertEquals(2, objectives.size());
        assertEquals("slayer-tower", objectives.get(0).getId());
        assertEquals(new WorldPoint(3413, 3550, 1), objectives.get(0).getWorldPoint());
        assertEquals("stronghold-slayer-cave", objectives.get(1).getId());
        assertEquals(new WorldPoint(2443, 9785, 0), objectives.get(1).getWorldPoint());
        assertTrue(objectives.get(1).getAliases().contains("Stronghold Slayer Dungeon"));
    }

    @Test
    public void discoversMonsterAndLocationPagesFromTaskGuide()
    {
        String wikiText = "{{Infobox Slayer\n|name = Aberrant spectres\n" +
            "|skillreq = {{SCP|Slayer|60}}\n}}\n" +
            "[[Aberrant spectre]]s can be assigned as a [[Slayer task]].\n" +
            "==Location Comparison==\n{| class=\"wikitable\"\n" +
            "|[[Slayer Tower]]\n|{{Map|1,2}}\n|-\n" +
            "|[[Stronghold Slayer Cave]]\n|{{Map|3,4}}\n|}\n";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        assertEquals("Aberrant spectre", expander.relatedPages(wikiText).get(0));
        assertTrue(expander.relatedPages(wikiText).contains("Slayer Tower"));
        assertTrue(expander.relatedPages(wikiText).contains("Stronghold Slayer Cave"));
    }

    @Test
    public void extractsWeaknessProtectionAndTransportation()
    {
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());
        String monsterText = "{{Infobox Monster\n" +
            "|attack style = [[Magic]]\n" +
            "|elementalweaknesstype = Air\n" +
            "|elementalweaknesspercent = 50\n}}\n" +
            "==Strengths and weaknesses==\n" +
            "A [[nose peg]] or [[Slayer helmet]] is required. Use [[Protect from Magic]].\n" +
            "==Drops==\nNothing relevant.";
        WikiSource monster = expander.parseMonsterPage("Aberrant spectre",
            "https://oldschool.runescape.wiki/w/Aberrant_spectre", monsterText);
        assertTrue(monster.getExcerpt().contains("attack style: Magic"));
        assertTrue(monster.getExcerpt().contains("elemental weakness: Air"));
        assertTrue(monster.getExcerpt().contains("elemental weakness bonus: 50"));
        assertTrue(monster.getExcerpt().contains("nose peg"));
        assertTrue(monster.getExcerpt().contains("Protect from Magic"));

        String locationText = "{{Infobox Location|name=Slayer Tower}}\n" +
            "The tower is north-west of [[Canifis]].\n" +
            "==Transportation==\n*Use a [[Slayer ring]] to teleport to the entrance.\n" +
            "*[[Fairy ring]] code {{Fairycode|CKS}} lands nearby.\n" +
            "==Layout==\n[[Banshee]]s occupy the east wing. A [[nose peg]] is required " +
            "before climbing the spiked chain to [[aberrant spectre]]s.\n";
        WikiSource location = expander.parseLocationPage("Slayer Tower",
            "https://oldschool.runescape.wiki/w/Slayer_Tower", locationText);
        assertTrue(location.getExcerpt().contains("north-west of Canifis"));
        assertTrue(location.getExcerpt().contains("Slayer ring"));
        assertTrue(location.getExcerpt().contains("Fairy ring"));
        assertTrue(location.getExcerpt().contains("interior layout and access hazards"));
        assertTrue(location.getExcerpt().contains("Banshees occupy the east wing"));
    }

    @Test
    public void treatsRedirectedMonsterPageAsTaskEvidence()
    {
        String wikiText = "{{Infobox Monster\n|attack style = [[Melee]]\n}}\n" +
            "Earth warriors are found in the [[Edgeville Dungeon]].\n" +
            "==Locations==\n{| class=\"wikitable\"\n|[[Edgeville Dungeon]]\n|}\n";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("Earth warrior",
            "https://oldschool.runescape.wiki/w/Earth_warrior", wikiText);

        assertTrue(source.getExcerpt().contains("attack style: Melee"));
        assertTrue(source.getExcerpt().contains("found in the Edgeville Dungeon"));
        assertTrue(source.getExcerpt().contains("Verified Locations"));
        assertTrue(expander.relatedPages(wikiText).contains("Edgeville Dungeon"));
    }

    @Test
    public void classifiesRedirectedRelatedPagesByContentInsteadOfRequestedTitle()
    {
        String json = "{\"query\":{\"pages\":[" +
            revisionPage("Earth warrior", "{{Infobox Monster\\n|attack style = [[Melee]]\\n}}") + "," +
            revisionPage("Edgeville Dungeon", "{{Infobox Location}}\\nA dungeon location.") + "]}}";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        java.util.List<WikiSource> sources = expander.relatedSources(json);

        assertTrue(sources.get(0).getExcerpt().contains("attack style: Melee"));
        assertTrue(sources.get(1).getExcerpt().contains("Verified location and route guidance"));
    }

    private static String revisionPage(String title, String content)
    {
        return "{\"title\":\"" + title + "\",\"fullurl\":\"https://oldschool.runescape.wiki/w/" +
            title.replace(" ", "_") + "\",\"revisions\":[{\"slots\":{\"main\":{\"content\":\"" +
            content + "\"}}}]}";
    }
}
