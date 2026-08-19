package com.gielinorguide;

import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class QuestPreparationPlannerTest
{
    @Test
    public void selectsTrainingEvidenceOnlyForMissingQuestSkills()
    {
        WikiResult requirements = new WikiResult(Collections.singletonList(new WikiSource(
            "Monkey Madness II - Requirements",
            "https://oldschool.runescape.wiki/w/Monkey_Madness_II#Details",
            "Verified quest requirements:\n" +
                "- 60 Firemaking (not boostable)\n" +
                "- 69 Slayer (not boostable)\n" +
                "- 70 Crafting (not boostable)\n" +
                "- 55 Agility (not boostable)\n" +
                "- 130 combined Attack and Strength")), true);
        String context = "- Real skill levels: Firemaking 55 (166636 XP), " +
            "Slayer 62 (333804 XP), Crafting 75 (1210421 XP), Agility 70 (737627 XP)";

        List<String> pages = QuestPreparationPlanner.missingTrainingPages(
            requirements, context);

        assertEquals(2, pages.size());
        assertEquals("Firemaking training", pages.get(0));
        assertEquals("Slayer training", pages.get(1));
    }

    @Test
    public void doesNotGuessMissingSkillsWithoutSharedLevels()
    {
        WikiResult requirements = new WikiResult(Collections.singletonList(new WikiSource(
            "Quest - Requirements", "https://example.invalid",
            "Verified quest requirements:\n- 60 Firemaking")), true);

        assertTrue(QuestPreparationPlanner.missingTrainingPages(
            requirements, "No player context was shared.").isEmpty());
    }

    @Test
    public void selectsTrainingEvidenceForMissingDiaryTierSkills()
    {
        WikiResult diary = new WikiResult(Collections.singletonList(new WikiSource(
            "Kourend & Kebos Diary - Easy tasks",
            "https://oldschool.runescape.wiki/w/Kourend_%26_Kebos_Diary#Easy",
            "Verified task set and requirements:\n1. Mine iron.\n  - 15 Mining\n" +
                "2. Make a potion.\n  - 12 Herblore")), true);
        String context = "- Real skill levels: Mining 10 (1154 XP), Herblore 20 (4470 XP)";

        List<String> pages = QuestPreparationPlanner.missingTrainingPages(diary, context);

        assertEquals(Collections.singletonList("Mining training"), pages);
    }
}
