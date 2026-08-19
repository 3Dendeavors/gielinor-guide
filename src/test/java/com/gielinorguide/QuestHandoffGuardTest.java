package com.gielinorguide;

import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestHandoffGuardTest
{
    private final QuestHandoffGuard guard = new QuestHandoffGuard();

    @Test
    public void blockedQuestListsRequirementsWithoutLeakingModelWalkthrough()
    {
        String modelAnswer = "Step 1: Talk to Ivy. Step 2: climb the ladder.";
        String context = "- Real skill levels: Thieving 70 (737627 XP), Farming 70 (737627 XP)\n" +
            "- Completed quests: Wanted!, Dream Mentor\n" + integrations();
        WikiResult wiki = requirements(
            "Verified quest requirements:\n" +
                "- 72 Thieving (not boostable)\n" +
                "- 65 Farming (not boostable)\n" +
                "- Completion of Defender of Varrock");

        String answer = guard.enforce(modelAnswer,
            "how do I do While Guthix Sleeps quest", "While Guthix Sleeps", context, wiki);

        assertTrue(answer.contains("You cannot start While Guthix Sleeps yet"));
        assertTrue(answer.contains("Thieving 70/72"));
        assertTrue(answer.contains("Complete Defender of Varrock"));
        assertTrue(answer.contains("select “While Guthix Sleeps”"));
        assertFalse(answer.contains("Step 1"));
        assertFalse(answer.contains("Talk to Ivy"));
    }

    @Test
    public void readyQuestHandsOffAllLiveStepsToQuestHelper()
    {
        String context = "- Real skill levels: Hunter 50 (101333 XP)\n" +
            "- Completed quests: none\n" + integrations();
        WikiResult wiki = requirements("Verified quest requirements:\n- 46 Hunter (not boostable)");

        String answer = guard.enforce("1. Talk to Alina. 2. Search the house.",
            "how do I do Children of the Sun quest", "Children of the Sun", context, wiki);

        assertTrue(answer.contains("satisfy every parsed start requirement"));
        assertTrue(answer.contains("select “Children of the Sun”"));
        assertTrue(answer.contains("Quest Helper owns the walkthrough"));
        assertFalse(answer.contains("Talk to Alina"));
        assertFalse(answer.contains("Search the house"));
    }

    @Test
    public void diaryHandsOffToExactTierWithoutRepeatingTaskList()
    {
        String answer = guard.enforce(
            "1. Mine iron. 2. Kill a sand crab. 3. Hand in a book.",
            "walk me through each step", "Kourend & Kebos Diary#Easy",
            integrations(), WikiResult.unavailable());

        assertTrue(answer.contains("select “Kourend & Kebos Easy”"));
        assertTrue(answer.contains("first incomplete task"));
        assertTrue(answer.contains("live task highlights"));
        assertFalse(answer.contains("Mine iron"));
        assertFalse(answer.contains("Kill a sand crab"));
    }

    @Test
    public void readinessPreservesPreparationAdviceAndDefersQuestHelper()
    {
        String context = "- Real skill levels: Firemaking 55 (166636 XP), " +
            "Slayer 62 (333804 XP)\n- Completed quests: Monkey Madness I\n";
        WikiResult wiki = requirements("Verified quest requirements:\n" +
            "- 60 Firemaking (not boostable)\n- 69 Slayer (not boostable)");
        String modelAnswer = "You still need Firemaking and Slayer. " +
            "Burn mahogany logs for the faster Firemaking option, or use the supplied " +
            "lower-cost method. Use Quest Helper now to begin.\n" +
            "Train Slayer through your best eligible master and suitable tasks.";

        String answer = guard.enforceReadiness(modelAnswer, "Monkey Madness II",
            context, wiki);

        assertTrue(answer.contains("Burn mahogany logs"));
        assertTrue(answer.contains("best eligible master"));
        assertFalse(answer.contains("Quest Helper now"));
        assertTrue(answer.endsWith(
            "Once those requirements are complete, open the Quest Helper sidebar and " +
                "select “Monkey Madness II”."));
    }

    @Test
    public void diaryBlockersReceivePreparationBeforeHelperHandoff()
    {
        String context = "- Real skill levels: Mining 10 (1154 XP), Herblore 20 (4470 XP)\n" +
            "- Completed quests: none\n" + integrations();
        WikiResult wiki = new WikiResult(Collections.singletonList(new WikiSource(
            "Kourend & Kebos Diary - Easy tasks",
            "https://oldschool.runescape.wiki/w/Kourend_%26_Kebos_Diary#Easy",
            "Verified task set and requirements:\n1. Mine iron.\n  - 15 Mining\n" +
                "2. Make a potion.\n  - 12 Herblore")), true);
        String modelAnswer = "You need 15 Mining. Mine iron for a practical route to 15. " +
            "Use Quest Helper now.";

        String answer = guard.enforce(modelAnswer,
            "what is the first thing i should do to complete my kourend diaries?",
            "Kourend & Kebos Diary#Easy", context, wiki);

        assertTrue(answer.contains("Mine iron for a practical route"));
        assertFalse(answer.contains("Quest Helper now"));
        assertTrue(answer.endsWith("select “Kourend & Kebos Easy”; it will then track the " +
            "first incomplete task and live route."));
    }

    @Test
    public void unrelatedTrainingRequirementsCannotBecomeQuestBlockers()
    {
        String context = "- Real skill levels: Slayer 62 (333804 XP), " +
            "Firemaking 55 (166636 XP), Sailing 1 (0 XP)\n" +
            "- Completed quests: Monkey Madness I\n";
        WikiResult wiki = new WikiResult(java.util.Arrays.asList(
            new WikiSource("Monkey Madness II - Requirements",
                "https://oldschool.runescape.wiki/w/Monkey_Madness_II#Details",
                "Verified quest requirements:\n" +
                    "- Completion of the following quests:\n" +
                    "- Enlightened Journey\n" +
                    "- The Eyes of Glouphrie\n" +
                    "- Recipe for Disaster (Freeing King Awowogei)\n" +
                    "- Monkey Madness I\n" +
                    "- 69 Slayer (not boostable)\n" +
                    "- 60 Firemaking (not boostable)"),
            new WikiSource("Fallen From Grace - Requirements",
                "https://oldschool.runescape.wiki/w/Fallen_From_Grace#Details",
                "Verified quest requirements:\n- 62 Sailing (not boostable)"),
            new WikiSource("Slayer training",
                "https://oldschool.runescape.wiki/w/Slayer_training",
                "Use an appropriate Slayer master.")), true);

        String answer = guard.enforceReadiness(
            "Train Slayer through Konar and use a fast Firemaking method.",
            "Monkey Madness II", context, wiki);

        assertTrue(answer.contains("Slayer 62/69"));
        assertTrue(answer.contains("Firemaking 55/60"));
        assertTrue(answer.contains("Complete Enlightened Journey"));
        assertTrue(answer.contains("Complete The Eyes of Glouphrie"));
        assertTrue(answer.contains("Recipe for Disaster (Freeing King Awowogei)"));
        assertFalse(answer.contains("Sailing 1/62"));
        assertFalse(answer.contains("Complete the following quests"));
        assertTrue(answer.contains("What is the best way to train Slayer from 62 to 69?"));
    }

    private static WikiResult requirements(String excerpt)
    {
        return new WikiResult(Collections.singletonList(new WikiSource(
            "Quest - Requirements", "https://oldschool.runescape.wiki/w/Quest", excerpt)), true);
    }

    private static String integrations()
    {
        return "RuneLite Quest Helper integration (local, authoritative): " +
            "Quest Helper is active; Shortest Path is active.";
    }
}
