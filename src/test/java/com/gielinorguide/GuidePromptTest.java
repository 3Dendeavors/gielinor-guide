package com.gielinorguide;

import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GuidePromptTest
{
    @Test
    public void activePromptIsLeanAndGoalFocused()
    {
        assertTrue(GuidePrompt.SYSTEM.length() < 2600);
        assertTrue(GuidePrompt.SYSTEM.contains("best way"));
        assertTrue(GuidePrompt.SYSTEM.contains("help me do this"));
        assertTrue(GuidePrompt.SYSTEM.contains("active Slayer task"));
        assertTrue(GuidePrompt.SYSTEM.contains(
            "do not make the player ask again for weakness information"));
        assertTrue(GuidePrompt.SYSTEM.contains("Shortest Path"));
        assertTrue(GuidePrompt.SYSTEM.contains("Treat completion lists as exhaustive"));
        assertTrue(GuidePrompt.SYSTEM.contains("Never use post-quest instructions"));
        assertTrue(GuidePrompt.SYSTEM.contains("recommend a completed diary tier"));
        assertFalse(GuidePrompt.SYSTEM.contains("STRICT EVIDENCE OUTPUT"));
    }

    @Test
    public void promptIncludesOnlyDestinationsResolvedForTheQuestion()
    {
        VerifiedLocation slayerTower = new LocationResolver().byId("slayer-tower");
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Bloodveld", "https://oldschool.runescape.wiki/w/Bloodveld",
            "Bloodvelds are demons with low conventional defence.")), true);

        String prompt = GuidePrompt.build(wiki, "- Task: Bloodvelds",
            Collections.singletonList(slayerTower), new TravelResolver());

        assertTrue(prompt.contains("Slayer Tower"));
        assertTrue(prompt.contains("Bloodvelds are demons"));
        assertTrue(prompt.contains("- Task: Bloodvelds"));
        assertFalse(prompt.contains("Falador Hairdresser"));
    }

    @Test
    public void unfinishedQuestCannotUsePostQuestPath()
    {
        VerifiedLocation guards = new LocationResolver().byId("skavid-map-city-guards");
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Skavid map", "https://oldschool.runescape.wiki/w/Skavid_map",
            "After Watchtower, a lost map can be freely reclaimed.")), true);

        String prompt = GuidePrompt.build(wiki,
            "- Completed quests (exhaustive; any quest absent from this list is not completed): " +
                "Dragon Slayer I, Waterfall Quest",
            Collections.singletonList(guards), new TravelResolver());

        assertTrue(prompt.contains("Treat completion lists as exhaustive"));
        assertTrue(prompt.contains("During Watchtower, first assemble the Ogre relic"));
        assertTrue(prompt.contains("Only after Watchtower is completed"));
        assertFalse(prompt.contains("Completed quests (exhaustive; any quest absent from this list " +
            "is not completed): Watchtower"));
    }
}
