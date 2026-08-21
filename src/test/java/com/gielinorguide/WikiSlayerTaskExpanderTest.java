package com.gielinorguide;

import com.google.gson.Gson;
import java.util.Collections;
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
    public void keepsQualifiedTaskOnlyAreaSeparateFromGeneralDungeonArea()
    {
        String wikiText = "==Location comparison==\n{| class=\"wikitable\"\n" +
            "!Location\n!Maplink\n|-\n|[[Brimhaven Dungeon]] (task only area)\n" +
            "|<!--{{Map|mapID=46|2661,9453|2670,9459}}-->\n|-\n" +
            "|[[Brimhaven Dungeon]]\n" +
            "|<!--{{Map|mapID=46|2704,9431|2739,9450}}-->\n|}";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        List<VerifiedLocation> objectives = expander.objectiveLocations(
            "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons", wikiText);

        assertEquals(2, objectives.size());
        assertEquals("brimhaven-dungeon-task-only-area", objectives.get(0).getId());
        assertEquals("Brimhaven Dungeon (task only area)", objectives.get(0).getName());
        assertEquals(new WorldPoint(2661, 9453, 0), objectives.get(0).getWorldPoint());
        assertEquals("brimhaven-dungeon", objectives.get(1).getId());
        assertEquals(new WorldPoint(2704, 9431, 0), objectives.get(1).getWorldPoint());
    }

    @Test
    public void acceptsPluralLocationComparisonsHeading()
    {
        String wikiText = "{{Infobox Slayer|name=Fire giants}}\n" +
            "The [[Giants' Den]] is a second alternative for this task.\n" +
            "==Location comparisons==\n{| class=\"wikitable\"\n" +
            "!Location\n!Maplink\n|-\n|[[Giants' Den]]\n" +
            "|<!--{{Map|1437,10077|1450,10090}}-->\n|}";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        List<VerifiedLocation> objectives = expander.objectiveLocations(
            "https://oldschool.runescape.wiki/w/Slayer_task/Fire_giants", wikiText);

        assertEquals(1, objectives.size());
        assertEquals("giants-den", objectives.get(0).getId());
        assertEquals("Giants' Den", objectives.get(0).getName());
        assertTrue(expander.relatedPages(wikiText).contains("Giants' Den"));
    }

    @Test
    public void retainsVariantComparisonForFamilyAssignments()
    {
        String wikiText = "{{Infobox Slayer|name=Metal dragons}}\n" +
            "For a fast task, players are recommended to kill bronze dragons.\n" +
            "==Slayer Unlocks==\nUnlocks\n" +
            "==Monster variants==\n{| class=\"wikitable\"\n" +
            "!Monster\n!Combat level\n!Slayer XP\n!Notes\n|-\n" +
            "|[[Bronze dragon]]\n|131\n|125\n|Weakest variant.\n|-\n" +
            "|[[Iron dragon]]\n|189\n|173.2\n|Second weakest variant.\n|}";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("Slayer task/Metal dragons",
            "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons", wikiText);

        assertTrue(source.getExcerpt().contains("Verified monster variants"));
        assertTrue(source.getExcerpt().contains("Bronze dragon"));
        assertTrue(source.getExcerpt().contains("Combat level"));
        assertTrue(source.getExcerpt().contains("Slayer XP"));
        assertTrue(source.getExcerpt().contains("Weakest variant"));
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
    public void prioritizesRecommendedFamilyVariantForCombatDetails()
    {
        String wikiText = "{{Infobox Slayer|name=Metal dragons}}\n" +
            "Unlike [[chromatic dragon]]s, these use long-range dragonfire. " +
            "For a fast task, players are recommended to kill [[Bronze dragon|bronze dragons]].\n" +
            "==Slayer Unlocks==\nUnlocks\n";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        assertEquals("Bronze dragon", expander.relatedPages(wikiText).get(0));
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
            "A complete protection sentence from the monster overview.\n" +
            "==Strengths and weaknesses==\n" +
            "A [[nose peg]] or [[Slayer helmet]] is required. Use [[Protect from Magic]].\n" +
            "==Drops==\nNothing relevant.";
        WikiSource monster = expander.parseMonsterPage("Aberrant spectre",
            "https://oldschool.runescape.wiki/w/Aberrant_spectre", monsterText);
        assertTrue(monster.getExcerpt().contains("attack style: Magic"));
        assertTrue(monster.getExcerpt().contains("elemental weakness: Air"));
        assertTrue(monster.getExcerpt().contains("elemental weakness bonus: 50"));
        assertTrue(monster.getExcerpt().contains("complete protection sentence"));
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
        assertTrue(location.getExcerpt().contains("CKS"));
        assertTrue(location.getExcerpt().contains("interior layout and access hazards"));
        assertTrue(location.getExcerpt().contains("Banshees occupy the east wing"));
    }

    @Test
    public void extractsConventionalDefenceStatsAlongsideDemonAttribute()
    {
        String wikiText = "{{Infobox Monster\n" +
            "|attributes = demon\n|attack style = [[Magical melee]]\n" +
            "|def = 30\n|mage = 1\n|dstab = 0\n|dslash = 0\n" +
            "|dcrush = 0\n|dmagic = 0\n|dlight = 0\n" +
            "|dstandard = 0\n|dheavy = 0\n}}\n" +
            "As demons, bloodvelds are susceptible to [[demonbane weapons|demonbane weaponry]].";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parseMonsterPage("Bloodveld",
            "https://oldschool.runescape.wiki/w/Bloodveld", wikiText);

        assertTrue(source.getExcerpt().contains("attributes: demon"));
        assertTrue(source.getExcerpt().contains("Defence level: 30"));
        assertTrue(source.getExcerpt().contains("Magic level: 1"));
        assertTrue(source.getExcerpt().contains("stab defence: 0"));
        assertTrue(source.getExcerpt().contains("slash defence: 0"));
        assertTrue(source.getExcerpt().contains("crush defence: 0"));
        assertTrue(source.getExcerpt().contains("magic defence: 0"));
        assertTrue(source.getExcerpt().contains("light ranged defence: 0"));
        assertTrue(source.getExcerpt().contains("standard ranged defence: 0"));
        assertTrue(source.getExcerpt().contains("heavy ranged defence: 0"));
        assertTrue(source.getExcerpt().contains("demonbane weaponry"));
    }

    @Test
    public void preservesTemplateBackedRouteCodesAndAccessLevels()
    {
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());
        String wikiText = "{{Infobox Location|name=Brimhaven Dungeon}}\n" +
            "A dungeon on Karamja.\n==Transportation==\n" +
            "*Use fairy ring code {{Fairycode|CKR}} and go north.\n" +
            "==Layout==\nAn axe is needed, requiring " +
            "{{SCP|Woodcutting|10|link=yes}}.";

        WikiSource source = expander.parseLocationPage("Brimhaven Dungeon",
            "https://oldschool.runescape.wiki/w/Brimhaven_Dungeon", wikiText);

        assertTrue(source.getExcerpt().contains("CKR"));
        assertTrue(source.getExcerpt().contains("10 Woodcutting"));
    }

    @Test
    public void usesLinkedLocationEntranceBeforeInteriorSlayerObjective()
    {
        VerifiedLocation interior = new VerifiedLocation(
            "brimhaven-dungeon-task-only-area",
            "Brimhaven Dungeon (task only area)",
            Collections.singletonList("Brimhaven Dungeon"),
            new WorldPoint(2661, 9453, 0),
            "Use this as the final objective; the entrance is only an access step.",
            "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons");
        WikiResult base = new WikiResult(Collections.emptyList(), true,
            Collections.singletonList(interior));
        String json = "{\"query\":{\"pages\":[" +
            revisionPage("Brimhaven Dungeon",
                "{{Infobox Location|name=Brimhaven Dungeon}}\\n" +
                    "{{Map|2744,3155|2760,3063|caption=Entrances}}") + "]}}";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        WikiResult routed = expander.applyRouteTargets(base, json);

        assertEquals(new WorldPoint(2661, 9453, 0),
            routed.getDestinations().get(0).getWorldPoint());
        assertEquals(new WorldPoint(2744, 3155, 0),
            routed.getDestinations().get(0).getRouteWorldPoint());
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
