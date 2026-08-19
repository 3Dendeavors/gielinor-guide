package com.gielinorguide;

import java.util.EnumMap;
import java.util.Arrays;
import java.util.Map;
import net.runelite.api.Skill;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestRequirementResolverTest
{
    private final QuestRequirementResolver resolver =
        new QuestRequirementResolver(new LocationResolver());

    @Test
    public void recognizesMonkeyMadnessTwoSkillQuestions()
    {
        assertTrue(resolver.supports("What skills do I have left before I can start Monkey Madness 2?"));
        assertTrue(resolver.supports("Can I start MM2?"));
        assertTrue(resolver.supports("MM2 reqs?"));
        assertTrue(resolver.supports("Am I ready for Monkey Madness two?"));
        assertTrue(resolver.supports("What stats do I need for M.M.2?"));
        assertTrue(resolver.supports("what should i do next in effort to complete mm2?"));
        assertFalse(resolver.supports("How do I get to Ape Atoll?"));
    }

    @Test
    public void understandsSkillFollowUpFromRecentQuestContext()
    {
        java.util.List<GuideMessage> history = Arrays.asList(
            new GuideMessage(GuideMessage.Role.USER,
                "what should i do next in effort to complete mm2?"),
            new GuideMessage(GuideMessage.Role.ASSISTANT,
                "First check the Monkey Madness II requirements."));

        assertTrue(resolver.supports("but my skills arent high enough right?", history));
        GuideResponse response = resolver.answer("but my skills arent high enough right?",
            qualifyingLevelsWithLowSlayer(), history).get();
        assertTrue(response.getAnswer().contains("Slayer: 62/69 (7 levels left)"));
    }

    @Test
    public void explicitDifferentQuestOverridesRecentMonkeyMadnessContext()
    {
        java.util.List<GuideMessage> history = Arrays.asList(
            new GuideMessage(GuideMessage.Role.USER, "what do i need for mm2"),
            new GuideMessage(GuideMessage.Role.ASSISTANT, "You need more Slayer."));

        assertFalse(resolver.supports("what do i need for at first light quest", history));
    }

    @Test
    public void doesNotHijackSkillTrainingFromRecentQuestContext()
    {
        java.util.List<GuideMessage> history = Arrays.asList(
            new GuideMessage(GuideMessage.Role.USER, "what do i need for mm2"),
            new GuideMessage(GuideMessage.Role.ASSISTANT, "You need more Firemaking."));

        assertFalse(resolver.supports("how should i level firemaking", history));
    }

    @Test
    public void reportsOnlyMissingLevels()
    {
        Map<Skill, Integer> levels = qualifyingLevels();
        levels.put(Skill.CRAFTING, 64);
        levels.put(Skill.HUNTER, 59);

        GuideResponse response = resolver.answer("MM2 skill requirements", levels).get();

        assertTrue(response.getAnswer().contains("Crafting: 64/70 (6 levels left)"));
        assertTrue(response.getAnswer().contains("Hunter: 59/60 (1 level left)"));
        assertFalse(response.getAnswer().contains("Slayer:"));
        assertTrue(response.getSources().get(0).getUrl().contains("Monkey_Madness_II"));
        assertTrue(response.getDestinations().isEmpty());
        assertTrue(response.getAnswer().contains("fastest way to train"));
        assertTrue(response.getAnswer().contains("cheapest way to train"));
    }

    @Test
    public void confirmsWhenAllSkillRequirementsAreMet()
    {
        GuideResponse response = resolver.answer("Can I start Monkey Madness II?", qualifyingLevels()).get();
        assertTrue(response.getAnswer().contains("already meet all six"));
        assertTrue(response.getAnswer().contains("quest and balloon-route requirements"));
        assertTrue(response.getDestinations().get(0).getName().contains("King Narnode"));
    }

    private static Map<Skill, Integer> qualifyingLevels()
    {
        Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
        levels.put(Skill.SLAYER, 69);
        levels.put(Skill.CRAFTING, 70);
        levels.put(Skill.HUNTER, 60);
        levels.put(Skill.AGILITY, 55);
        levels.put(Skill.THIEVING, 55);
        levels.put(Skill.FIREMAKING, 60);
        return levels;
    }

    private static Map<Skill, Integer> qualifyingLevelsWithLowSlayer()
    {
        Map<Skill, Integer> levels = qualifyingLevels();
        levels.put(Skill.SLAYER, 62);
        return levels;
    }
}
