package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.runelite.api.Skill;

public final class QuestRequirementResolver
{
    private static final String MONKEY_MADNESS_II_URL =
        "https://oldschool.runescape.wiki/w/Monkey_Madness_II";
    private static final Map<Skill, Integer> MONKEY_MADNESS_II_SKILLS;
    private final LocationResolver locationResolver;

    static
    {
        Map<Skill, Integer> requirements = new EnumMap<>(Skill.class);
        requirements.put(Skill.SLAYER, 69);
        requirements.put(Skill.CRAFTING, 70);
        requirements.put(Skill.HUNTER, 60);
        requirements.put(Skill.AGILITY, 55);
        requirements.put(Skill.THIEVING, 55);
        requirements.put(Skill.FIREMAKING, 60);
        MONKEY_MADNESS_II_SKILLS = Collections.unmodifiableMap(requirements);
    }

    public QuestRequirementResolver(LocationResolver locationResolver)
    {
        this.locationResolver = locationResolver;
    }

    public boolean supports(String question)
    {
        return supports(question, Collections.emptyList());
    }

    public boolean supports(String question, List<GuideMessage> history)
    {
        if (WikiQueryPlanner.isSkillTrainingQuestion(question))
        {
            return false;
        }
        String normalized = normalize(question);
        boolean namesQuest = namesMonkeyMadnessTwo(normalized);
        boolean explicitlyNamesAnotherQuest = !namesQuest &&
            (normalized.contains(" quest") || normalized.startsWith("quest ") ||
                WikiPageCatalog.matchQuestion(question)
                    .filter(page -> !"Monkey Madness II".equals(page)).isPresent());
        boolean recentQuestContext = false;
        int first = Math.max(0, history.size() - 6);
        for (int i = first; !explicitlyNamesAnotherQuest && i < history.size(); i++)
        {
            if (namesMonkeyMadnessTwo(normalize(history.get(i).getText())))
            {
                recentQuestContext = true;
                break;
            }
        }
        boolean asksRequirements = normalized.contains("skill") ||
            normalized.contains("stat") || normalized.contains("level") ||
            normalized.contains("requirement") || normalized.contains("reqs") ||
            normalized.contains("req ") || normalized.endsWith(" req") ||
            normalized.contains("need") || normalized.contains("ready") ||
            normalized.contains("start") || normalized.contains("complete") ||
            normalized.contains("finish") || normalized.contains("next") ||
            normalized.contains("left") || normalized.contains("blocking") ||
            normalized.startsWith("can i") || normalized.startsWith("can my account");
        return (namesQuest || recentQuestContext) && asksRequirements;
    }

    private static boolean namesMonkeyMadnessTwo(String normalized)
    {
        return normalized.contains("monkey madness 2") ||
            normalized.contains("monkey madness ii") || normalized.contains("monkey madness two") ||
            normalized.contains("mm2") || normalized.contains("mm 2") ||
            normalized.contains("mmii") || normalized.contains("mm ii") ||
            normalized.contains("m m 2");
    }

    public Optional<GuideResponse> answer(String question, Map<Skill, Integer> levels)
    {
        return answer(question, levels, Collections.emptyList());
    }

    public Optional<GuideResponse> answer(String question, Map<Skill, Integer> levels,
        List<GuideMessage> history)
    {
        if (!supports(question, history))
        {
            return Optional.empty();
        }

        List<String> missing = new ArrayList<>();
        Skill suggestedSkill = null;
        int suggestedCurrent = 0;
        int suggestedRequired = 0;
        for (Map.Entry<Skill, Integer> requirement : MONKEY_MADNESS_II_SKILLS.entrySet())
        {
            int current = levels.getOrDefault(requirement.getKey(), 1);
            int required = requirement.getValue();
            if (current < required)
            {
                if (suggestedSkill == null)
                {
                    suggestedSkill = requirement.getKey();
                    suggestedCurrent = current;
                    suggestedRequired = required;
                }
                missing.add("- " + requirement.getKey().getName() + ": " + current + "/" +
                    required + " (" + (required - current) + " level" +
                    (required - current == 1 ? "" : "s") + " left)");
            }
        }

        String answer;
        if (missing.isEmpty())
        {
            answer = "You already meet all six skill-level requirements for Monkey Madness II.\n\n" +
                "The levels are not boostable. You must also meet the quest and balloon-route requirements listed in the Wiki source below.";
        }
        else
        {
            answer = "You still need these levels before you meet the Monkey Madness II skill requirements:\n" +
                String.join("\n", missing) + "\n\n" +
                "These levels are not boostable. This checks skills only; the quest and balloon-route requirements are listed in the Wiki source below.\n\n" +
                "Useful next questions:\n" +
                "- What is the fastest way to train " + suggestedSkill.getName() + " from " +
                    suggestedCurrent + " to " + suggestedRequired + "?\n" +
                "- What is the cheapest way to train " + suggestedSkill.getName() + " from " +
                    suggestedCurrent + " to " + suggestedRequired + "?";
        }

        WikiSource source = new WikiSource("Monkey Madness II - OSRS Wiki",
            MONKEY_MADNESS_II_URL,
            "Verified skill requirements: 69 Slayer, 70 Crafting, 60 Hunter, " +
                "55 Agility, 55 Thieving, and 60 Firemaking; none are boostable.");
        VerifiedLocation questStart = locationResolver.byId("king-narnode-shareen");
        List<VerifiedLocation> destinations = !missing.isEmpty() || questStart == null
            ? Collections.emptyList()
            : Collections.singletonList(questStart);
        return Optional.of(new GuideResponse(answer,
            Collections.singletonList(source), destinations));
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
