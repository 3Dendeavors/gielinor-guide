package com.gielinorguide;

import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SlayerAnswerGuardTest
{
    private final VerifiedLocation stronghold = new VerifiedLocation(
        "stronghold-slayer-cave", "Stronghold Slayer Cave",
        Arrays.asList("stronghold slayer cave", "stronghold slayer dungeon"),
        new WorldPoint(2428, 3425, 0), "Verified entrance.",
        "https://oldschool.runescape.wiki/w/Stronghold_Slayer_Cave");
    private final SlayerAnswerGuard guard = new SlayerAnswerGuard(
        new LocationResolver());

    @Test
    public void replacesRefusalWithVerifiedActionableFacts()
    {
        WikiResult wiki = wikiResult();
        String context = "- Equipment: Nose peg, Trident of the swamp\n" +
            "- Task: Aberrant Spectres\n- Remaining: 10\n" +
            "- Assigned area: none specified by RuneLite";

        SlayerAnswerGuard.Result result = guard.enforce(
            "I couldn't verify their location, weaknesses, or route, so I won't guess.",
            context, wiki, Collections.singletonList(stronghold));

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains("10 Aberrant Spectres"));
        assertTrue(result.getAnswer().contains("Slayer Tower"));
        assertTrue(result.getAnswer().contains("From Canifis"));
        assertTrue(result.getAnswer().contains("61 Agility spiked chain"));
        assertTrue(result.getAnswer().contains("nose peg is already equipped"));
        assertTrue(result.getAnswer().contains("Protect from Magic"));
        assertTrue(result.getAnswer().contains("attack with Magic"));
        assertTrue(result.getAnswer().contains("Air (50%)"));
        assertEquals("slayer-tower",
            result.getDestinations().get(0).getId());
    }

    @Test
    public void preservesCompleteAnswer()
    {
        String complete = "Go to Slayer Tower from Canifis. Keep your nose peg equipped, " +
            "use Protect from Magic against their Magic attacks, and use Air spells " +
            "for their Air weakness.";
        SlayerAnswerGuard.Result result = guard.enforce(complete,
            "- Task: Aberrant Spectres\n- Assigned area: none specified by RuneLite",
            wikiResult(), Collections.singletonList(stronghold));

        assertFalse(result.wasReplaced());
        assertEquals(complete, result.getAnswer());
        assertEquals("slayer-tower",
            result.getDestinations().get(0).getId());
    }

    @Test
    public void reviewedProfileSurvivesUnavailableWikiLookup()
    {
        String context = "- Equipment: Nose peg, Trident of the swamp\n" +
            "- Task: Aberrant Spectres\n- Remaining: 10\n" +
            "- Assigned area: none specified by RuneLite";
        SlayerAnswerGuard.Result result = guard.enforce(
            "You have 10 Aberrant Spectres remaining.", context,
            WikiResult.unavailable(), Collections.emptyList());

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains("Slayer Tower"));
        assertTrue(result.getAnswer().contains("From Canifis"));
        assertTrue(result.getAnswer().contains("61 Agility spiked chain"));
        assertTrue(result.getAnswer().contains("nose peg is already equipped"));
        assertTrue(result.getAnswer().contains("Protect from Magic"));
        assertTrue(result.getAnswer().contains("Air (50%)"));
        assertFalse(result.getAnswer().contains("lower-attention"));
        assertEquals("slayer-tower",
            result.getDestinations().get(0).getId());
    }

    @Test
    public void countOnlyAnswerFallsBackToGenericVerifiedTaskGuidance()
    {
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Earth warrior - Combat and locations",
            "https://oldschool.runescape.wiki/w/Earth_warrior",
            "Verified monster combat details:\n- attack style: Melee\n" +
                "Earth warriors are found in a dirt-lined chamber in the Edgeville Dungeon. " +
                "The chamber is in the Wilderness, so watch for player killers. " +
                "Access requires crossing monkey bars with 15 Agility. " +
                "It is recommended to use crush weapons or Magic. " +
                "It is recommended to bring food and an emergency teleport.")), true);
        SlayerAnswerGuard.Result result = guard.enforce(
            "You have 104 Earth Warriors remaining.",
            "- Task: Earth Warriors\n- Remaining: 104\n" +
                "- Assigned area: none specified by RuneLite",
            wiki, Collections.emptyList());

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains("Edgeville Dungeon"));
        assertTrue(result.getAnswer().contains("Wilderness"));
        assertTrue(result.getAnswer().contains("attack with Melee"));
        assertTrue(result.getAnswer().contains("15 Agility"));
        assertTrue(result.getAnswer().contains("crush weapons or Magic"));
        assertTrue(result.getAnswer().contains("emergency teleport"));
    }

    @Test
    public void neverPresentsTaskCountAsCompleteGuidance()
    {
        SlayerAnswerGuard.Result result = guard.enforce(
            "You have 104 Earth Warriors remaining.",
            "- Task: Earth Warriors\n- Remaining: 104\n" +
                "- Assigned area: none specified by RuneLite",
            WikiResult.unavailable(), Collections.emptyList());

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains("task count alone is not a complete answer"));
    }

    @Test
    public void assignedAreaOverridesReviewedDefaultLocation()
    {
        SlayerAnswerGuard.Result result = guard.enforce(
            "Go to Slayer Tower from Canifis and use Protect from Magic against " +
                "their Magic attacks with a nose peg and Air spells.",
            "- Equipment: Nose peg\n- Task: Aberrant Spectres\n- Remaining: 129\n" +
                "- Assigned area: Stronghold Slayer Dungeon",
            wikiResult(), Collections.singletonList(stronghold));

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains(
            "Shortest Path handles navigation to Stronghold Slayer Cave"));
        assertTrue(result.getAnswer().contains("restricted to Stronghold Slayer Dungeon"));
        assertFalse(result.getAnswer().contains("use a spirit tree to Tree Gnome Stronghold"));
        assertFalse(result.getAnswer().contains("From Canifis"));
        assertEquals("stronghold-slayer-cave", result.getDestinations().get(0).getId());
    }

    @Test
    public void assignedAreaPreservesWikiVerifiedInteriorObjective()
    {
        VerifiedLocation interior = new VerifiedLocation(
            "stronghold-slayer-cave", "Stronghold Slayer Cave",
            Arrays.asList("Stronghold Slayer Cave", "Stronghold Slayer Dungeon"),
            new WorldPoint(2443, 9785, 0),
            "Use this as the final objective; the entrance is only an access step.",
            "https://oldschool.runescape.wiki/w/Slayer_task/Aberrant_spectres#Locations");

        SlayerAnswerGuard.Result result = guard.enforce(
            "Go to Stronghold Slayer Cave and use a nose peg, Protect from Magic, " +
                "and Air spells against their Magic attacks.",
            "- Equipment: Nose peg\n- Task: Aberrant Spectres\n- Remaining: 129\n" +
                "- Assigned area: Stronghold Slayer Dungeon",
            wikiResult(), Collections.singletonList(interior));

        assertEquals(new WorldPoint(2443, 9785, 0),
            result.getDestinations().get(0).getWorldPoint());
        assertTrue(result.getDestinations().get(0).getGuidance().contains("final objective"));
    }

    @Test
    public void familyTaskChoosesRecommendedVariantAndIncludesVerifiedRoute()
    {
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Slayer task/Metal dragons - Combat and location comparison",
            "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons",
            "Verified monster combat details:\n" +
                "- attack style: Slash, Dragonfire\n" +
                "- elemental weakness: Earth\n" +
                "- elemental weakness bonus: 50\n" +
                "All metal dragons use melee and long range dragonfire. Unlike chromatic dragons, " +
                "Protect from Magic does not block it, making an anti-dragon shield mandatory " +
                "if not using a super antifire potion.\n" +
                "An anti-dragon shield coupled with a regular antifire potion is necessary " +
                "for full dragonfire protection. A super antifire potion provides complete " +
                "protection from dragonfire without the need for a shield. With complete " +
                "protection, fighting at range avoids all damage.\n" +
                "Melee users are recommended to use Protect from Melee.\n" +
                "Metal dragons are susceptible to the dragon hunter lance, dragon hunter " +
                "crossbow and dragon hunter wand.\n" +
                "They are weakest to stab and heavy ranged attacks.\n" +
                "If players are seeking a fast task, they are recommended to kill bronze " +
                "dragons at Brimhaven Dungeon's slayer-only area because they are the weakest variant.\n" +
                "Verified monster variants:\nMonster | Combat level | Slayer XP\n" +
                "Bronze dragon | 131 | 125 | Weakest variant.\n" +
                "Fairy ring code CKR and then north to the dungeon.\n" +
                "An axe is needed if entering via the north entrance, requiring 10 Woodcutting.\n" +
                "875 coins entry is charged each time, or a one-time fee can be paid.")),
            true);
        VerifiedLocation taskOnly = new VerifiedLocation(
            "brimhaven-dungeon-task-only-area",
            "Brimhaven Dungeon (task only area)",
            Collections.singletonList("Brimhaven Dungeon"),
            new WorldPoint(2661, 9453, 0),
            new WorldPoint(2744, 3155, 0),
            "Use this as the final objective; the entrance is only an access step.",
            "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons#Location_comparison");
        VerifiedLocation general = new VerifiedLocation(
            "brimhaven-dungeon", "Brimhaven Dungeon",
            Collections.singletonList("Brimhaven Dungeon"),
            new WorldPoint(2704, 9431, 0),
            new WorldPoint(2744, 3155, 0),
            "Use this as the final objective; the entrance is only an access step.",
            "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons#Location_comparison");

        SlayerAnswerGuard.Result result = guard.enforce(
            "You have 39 Metal Dragons remaining.",
            "- Task: Metal Dragons\n- Remaining: 39\n" +
                "- Assigned area: Brimhaven Dungeon",
            wiki, Arrays.asList(taskOnly, general));

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains("bronze dragons"));
        assertTrue(result.getAnswer().contains("Fast task / points"));
        assertFalse(result.getAnswer().contains("XP/hour"));
        assertTrue(result.getAnswer(),
            result.getAnswer().contains("stab and heavy ranged"));
        assertTrue(result.getAnswer().contains("Earth (50%)"));
        assertTrue(result.getAnswer().contains("dragon hunter lance"));
        assertTrue(result.getAnswer().contains("Brimhaven Dungeon (task only area)"));
        assertTrue(result.getAnswer().contains("verified entrance first"));
        assertFalse(result.getAnswer().contains("CKR"));
        assertTrue(result.getAnswer().contains("anti-dragon shield"));
        assertTrue(result.getAnswer().contains("super antifire potion by itself"));
        assertTrue(result.getAnswer().contains("stay outside melee range"));
        assertTrue(result.getAnswer().contains("regular antifire potion"));
        assertTrue(result.getAnswer().contains("Protect from Melee"));
        assertTrue(result.getAnswer().contains("frees the shield slot for offensive gear"));
        assertTrue(result.getAnswer().contains("If Shortest Path uses the north entrance"));
        assertTrue(result.getAnswer().contains("875 coins"));
        assertFalse(result.getAnswer().contains("1,000,000"));
        assertFalse(result.getAnswer().contains("Grand Exchange"));
        assertFalse(result.getAnswer().contains("- Travel:"));
        assertFalse(result.getAnswer().contains("- Getting there:"));
        assertFalse(result.getAnswer().contains("- Access option:"));
        long nonEmptyLines = Arrays.stream(result.getAnswer().split("\\R"))
            .filter(line -> !line.trim().isEmpty()).count();
        assertTrue(nonEmptyLines <= 7);
        assertEquals("brimhaven-dungeon-task-only-area",
            result.getDestinations().get(0).getId());
        assertEquals(new WorldPoint(2744, 3155, 0),
            result.getDestinations().get(0).getRouteWorldPoint());
    }

    @Test
    public void assignedAreaNeverFallsBackToUnrelatedGroundedDestination()
    {
        VerifiedLocation grandExchange = new LocationResolver().byId("grand-exchange");
        SlayerAnswerGuard.Result result = guard.enforce(
            "Go to the Grand Exchange for this task.",
            "- Task: Metal Dragons\n- Remaining: 39\n" +
                "- Assigned area: Brimhaven Dungeon",
            new WikiResult(Collections.singletonList(new WikiSource(
                "Slayer task/Metal dragons",
                "https://oldschool.runescape.wiki/w/Slayer_task/Metal_dragons",
                "Bronze dragons are found in Brimhaven Dungeon.")), true),
            Collections.singletonList(grandExchange));

        assertTrue(result.wasReplaced());
        assertFalse(result.getAnswer().contains("Grand Exchange"));
        assertTrue(result.getDestinations().isEmpty());
    }

    @Test
    public void fastTaskDoesNotPreferHigherLevelVariantForXpPerKill()
    {
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Slayer task/Fire giants - Combat and location comparison",
            "https://oldschool.runescape.wiki/w/Slayer_task/Fire_giants",
            "Verified monster combat details:\n" +
                "- attack style: Slash\n" +
                "- elemental weakness: Water\n" +
                "- elemental weakness bonus: 100\n" +
                "The Giants' Den allows for a cannon and shares the Catacombs drop table.\n" +
                "The level 109 Fire giants should be prioritised for maximum xp because " +
                "they have more hitpoints but lower Defence than level 104s.")), true);
        VerifiedLocation giantsDen = new VerifiedLocation(
            "giants-den", "Giants' Den", Collections.singletonList("Giants Den"),
            new WorldPoint(1437, 10077, 0),
            "Use this verified Fire giant assignment location.",
            "https://oldschool.runescape.wiki/w/Slayer_task/Fire_giants");

        SlayerAnswerGuard.Result result = guard.enforce(
            "Attack the level 109 fire giants for better XP. Use your cannon and Water spells.",
            "- Task: Fire Giants\n- Remaining: 50\n- Assigned area: Giants' Den\n" +
                "- Bank snapshot: Dwarf multicannon, Steel cannonball x1,789",
            wiki, Collections.singletonList(giantsDen));

        assertTrue(result.wasReplaced());
        assertFalse(result.getAnswer().contains("level 109"));
        assertFalse(result.getAnswer().contains("better XP"));
        assertTrue(result.getAnswer().contains("Giants' Den allows a dwarf multicannon"));
        assertTrue(result.getAnswer().contains("1,789 steel cannonballs"));
        assertTrue(result.getAnswer().contains("Water (100%)"));
        assertTrue(result.getAnswer().contains("Protect from Melee only if fighting next to them"));
        assertEquals("giants-den", result.getDestinations().get(0).getId());
    }

    @Test
    public void focusedWeaknessFollowUpExplainsNormalStatsAndOptionalDemonbane()
    {
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Bloodveld - Combat details",
            "https://oldschool.runescape.wiki/w/Bloodveld",
            "Verified monster combat details:\n" +
                "- attack style: Magical melee\n- attributes: demon\n" +
                "- Defence level: 30\n- Magic level: 1\n" +
                "- stab defence: 0\n- slash defence: 0\n- crush defence: 0\n" +
                "- magic defence: 0\n- light ranged defence: 0\n" +
                "- standard ranged defence: 0\n- heavy ranged defence: 0\n" +
                "As demons, bloodvelds are susceptible to demonbane weaponry.")), true);

        SlayerAnswerGuard.Result result = guard.enforce(
            "what are bloodvelds weak to",
            "I could not verify a specific elemental weakness, so use demonbane.",
            "- Task: Bloodvelds\n- Remaining: 140\n- Assigned area: Slayer Tower",
            wiki, Collections.singletonList(
                new LocationResolver().byId("slayer-tower")));

        assertTrue(result.wasReplaced());
        assertTrue(result.getDestinations().isEmpty());
        assertTrue(result.getAnswer().contains("optional specialty benefit"));
        assertTrue(result.getAnswer().contains("Defence level 30"));
        assertTrue(result.getAnswer().contains("Magic level 1"));
        assertTrue(result.getAnswer().contains("stab 0"));
        assertTrue(result.getAnswer().contains("slash 0"));
        assertTrue(result.getAnswer().contains("crush 0"));
        assertTrue(result.getAnswer().contains("light ranged 0"));
        assertTrue(result.getAnswer().contains("no elemental weakness"));
        assertTrue(result.getAnswer().contains("strongest conventional setup"));
    }

    @Test
    public void generalTaskHelpIncludesWeaknessStatsWithoutASecondPrompt()
    {
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Dagannoth - Combat details",
            "https://oldschool.runescape.wiki/w/Dagannoth",
            "Verified monster combat details:\n" +
                "- attack style: Ranged, Stab\n" +
                "- Defence level: 70\n- Magic level: 1\n" +
                "- stab defence: 0\n- slash defence: 0\n- crush defence: 0\n" +
                "- magic defence: 0\n- light ranged defence: 0\n" +
                "- standard ranged defence: 0\n- heavy ranged defence: 0\n")), true);
        VerifiedLocation lighthouse = new VerifiedLocation(
            "lighthouse-dungeon", "Lighthouse Dungeon",
            Collections.singletonList("Lighthouse"),
            new WorldPoint(2510, 10006, 0),
            "Use this verified Dagannoth assignment location.",
            "https://oldschool.runescape.wiki/w/Lighthouse");

        SlayerAnswerGuard.Result result = guard.enforce(
            "help me with my slayer task",
            "Kill dagannoth in the Lighthouse Dungeon. Expect ranged and melee attacks.",
            "- Task: Dagannoth\n- Remaining: 147\n- Assigned area: Lighthouse",
            wiki, Collections.singletonList(lighthouse));

        assertTrue(result.wasReplaced());
        assertTrue(result.getAnswer().contains("Conventional defence stats"));
        assertTrue(result.getAnswer().contains("Defence level 70"));
        assertTrue(result.getAnswer().contains("no elemental weakness"));
        assertTrue(result.getAnswer().contains("They attack with Ranged, Stab"));
        assertEquals("lighthouse-dungeon", result.getDestinations().get(0).getId());
    }

    private static WikiResult wikiResult()
    {
        return new WikiResult(Arrays.asList(
            new WikiSource("Aberrant spectre - Combat details",
                "https://oldschool.runescape.wiki/w/Aberrant_spectre",
                "Verified monster combat details:\n" +
                    "- attack style: Magic\n" +
                    "- elemental weakness: Air\n" +
                    "- elemental weakness bonus: 50\n" +
                    "A nose peg or Slayer helmet is required when fighting aberrant spectres. " +
                    "Protect from Magic will completely neutralize their normal attack."),
            new WikiSource("Slayer task/Aberrant spectres",
                "https://oldschool.runescape.wiki/w/Slayer_task/Aberrant_spectres",
                "Bringing a herb sack and seed box is recommended.")), true);
    }
}
