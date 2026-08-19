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
        new LocationResolver(), new TravelResolver());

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
        assertTrue(result.getAnswer().contains("Go to: Stronghold Slayer Cave"));
        assertTrue(result.getAnswer().contains("restricted to Stronghold Slayer Dungeon"));
        assertTrue(result.getAnswer().contains("use a spirit tree to Tree Gnome Stronghold"));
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
