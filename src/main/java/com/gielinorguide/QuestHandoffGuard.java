package com.gielinorguide;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps quest and diary guidance subordinate to Quest Helper's live state. */
final class QuestHandoffGuard
{
    private static final String SKILLS =
        "Attack|Strength|Defence|Ranged|Prayer|Magic|Runecraft|Construction|" +
        "Hitpoints|Agility|Herblore|Thieving|Crafting|Fletching|Slayer|Hunter|" +
        "Mining|Smithing|Fishing|Cooking|Firemaking|Woodcutting|Farming|Sailing";
    private static final Pattern REQUIRED_SKILL = Pattern.compile(
        "(?im)^\\s*-\\s*(\\d{1,3})\\s+(" + SKILLS + ")\\b([^\\r\\n]*)");
    private static final Pattern PLAYER_SKILL = Pattern.compile(
        "(?i)\\b(" + SKILLS + ")\\s+(\\d{1,3})\\s*\\(");
    private static final Pattern REQUIRED_QUEST = Pattern.compile(
        "(?im)^-\\s*Completion of\\s+([^\\r\\n]+)");
    private static final Pattern COMPLETED_QUESTS = Pattern.compile(
        "(?im)^-\\s*Completed quests:\\s*(.+)$");
    private static final Pattern INTEGRATION_STATUS = Pattern.compile(
        "(?i)Quest Helper is ([^;]+); Shortest Path is ([^.]+)");
    private static final Pattern QUEST_HELPER_SENTENCE = Pattern.compile(
        "(?im)(^|(?<=[.!?]))[ \\t]*[^\\n.!?]*\\bQuest Helper\\b[^\\n.!?]*[.!?]?");

    String enforce(String answer, String question, String plannedQuery,
        String playerContext, WikiResult wikiResult)
    {
        boolean diary = WikiQueryPlanner.isAchievementDiaryWalkthroughQuestion(
            question, plannedQuery);
        boolean quest = WikiQueryPlanner.isQuestWalkthroughQuestion(question, plannedQuery);
        if (!diary && !quest)
        {
            return answer;
        }

        String helperName = diary
            ? WikiQueryPlanner.achievementDiaryHelperName(plannedQuery)
            : WikiQueryPlanner.stripSection(plannedQuery);
        IntegrationStatus integrations = integrationStatus(playerContext);
        if (diary)
        {
            Requirements requirements = requirements(wikiResult, plannedQuery);
            List<String> blockers = blockers(requirements, playerProgress(playerContext));
            if (!blockers.isEmpty())
            {
                return readinessAnswer(answer, helperName, blockers,
                    "Once those requirements are complete, open the Quest Helper sidebar and " +
                        "select “" + helperName + "”; it will then track the first incomplete " +
                        "task and live route.");
            }
            return handoff(helperName, integrations,
                "Quest Helper tracks completed diary tasks and supplies the live task highlights. " +
                "Use its first incomplete task rather than a fixed order from this chat.");
        }

        Requirements requirements = requirements(wikiResult, plannedQuery);
        PlayerProgress progress = playerProgress(playerContext);
        List<String> blockers = blockers(requirements, progress);
        if (!blockers.isEmpty())
        {
            return readinessAnswer(answer, helperName, blockers,
                "Once those requirements are complete, open the Quest Helper sidebar and " +
                    "select “" + helperName + "”; it will then own the walkthrough and route.");
        }

        String readiness = requirements.hasAny() && progress.hasSkills && progress.hasQuests
            ? "Your shared skills and completed quests satisfy every parsed start requirement. "
            : "I could not verify every start requirement from the enabled player context. " +
                "Confirm the requirements shown in Quest Helper before starting. ";
        return readiness + handoff(helperName, integrations,
            "Quest Helper owns the walkthrough, current step, map highlights, and Shortest Path route.");
    }

    String enforceReadiness(String answer, String plannedQuery, String playerContext,
        WikiResult wikiResult)
    {
        String helperName = WikiQueryPlanner.stripSection(plannedQuery);
        Requirements requirements = requirements(wikiResult, plannedQuery);
        PlayerProgress progress = playerProgress(playerContext);
        List<String> blockers = blockers(requirements, progress);
        if (!blockers.isEmpty())
        {
            return readinessAnswer(answer, helperName, blockers,
                "Once those requirements are complete, open the Quest Helper sidebar and " +
                    "select “" + helperName + "”.");
        }
        String cleaned = withoutQuestHelperSentences(answer);
        String handoff = requirements.hasAny() && progress.hasSkills && progress.hasQuests
            ? "Your shared account context meets every parsed start requirement. Open the " +
                "Quest Helper sidebar and select “" + helperName + "” to begin."
            : "After Quest Helper confirms the remaining requirements, select “" +
                helperName + "” there to begin.";
        return cleaned.isEmpty() ? handoff : cleaned + "\n\n" + handoff;
    }

    private static String readinessAnswer(String answer, String helperName,
        List<String> blockers, String handoff)
    {
        String cleaned = withoutQuestHelperSentences(answer);
        if (!mentionsEveryBlocker(cleaned, blockers))
        {
            String verified = "You cannot start " + helperName + " yet.\n\n" +
                "Missing verified requirements:\n- " + String.join("\n- ", blockers);
            boolean unsafeStartAdvice = normalize(cleaned).matches(
                ".*\\b(?:speak|talk) to\\b.*\\b(?:begin|start)\\b.*") ||
                normalize(cleaned).matches(".*\\b(?:begin|start) (?:the )?quest\\b.*") ||
                normalize(cleaned).matches(".*\\bstep 1\\b.*");
            cleaned = cleaned.isEmpty() || unsafeStartAdvice
                ? verified : verified + "\n\n" + cleaned;
        }
        String suggestions = followUpSuggestions(blockers);
        if (!suggestions.isEmpty() && !normalize(cleaned).contains("useful next questions"))
        {
            cleaned += "\n\nUseful next questions:\n" + suggestions;
        }
        return cleaned + "\n\n" + handoff;
    }

    private static boolean mentionsEveryBlocker(String answer, List<String> blockers)
    {
        String normalized = normalize(answer);
        for (String blocker : blockers)
        {
            String subject = blocker.startsWith("Complete ")
                ? blocker.substring("Complete ".length())
                : blocker.replaceFirst("\\s+\\d+.*$", "");
            if (!normalized.contains(normalize(subject)))
            {
                return false;
            }
        }
        return true;
    }

    private static String withoutQuestHelperSentences(String answer)
    {
        return QUEST_HELPER_SENTENCE.matcher(answer == null ? "" : answer)
            .replaceAll(" ").replaceAll("[ \\t]+", " ")
            .replaceAll(" *\\n *", "\n").replaceAll("\\n{3,}", "\n\n").trim();
    }

    private static String followUpSuggestions(List<String> blockers)
    {
        List<String> questions = new ArrayList<>();
        Pattern skill = Pattern.compile("^([A-Za-z]+) (\\d+)/(\\d+)");
        for (String blocker : blockers)
        {
            Matcher levels = skill.matcher(blocker);
            if (levels.find())
            {
                questions.add("- What is the best way to train " + levels.group(1) +
                    " from " + levels.group(2) + " to " + levels.group(3) + "?");
            }
            else if (blocker.startsWith("Complete "))
            {
                questions.add("- What do I need to start " +
                    blocker.substring("Complete ".length()) + "?");
            }
            if (questions.size() == 2)
            {
                break;
            }
        }
        return String.join("\n", questions);
    }

    private static String handoff(String helperName, IntegrationStatus integrations,
        String reason)
    {
        return reason + "\n\n" + selection(helperName, integrations) +
            " After you select it, follow its current highlighted step; Gielinor Guide will not " +
            "duplicate a static walkthrough that can drift out of sync.";
    }

    private static String selection(String helperName, IntegrationStatus integrations)
    {
        String status = "Quest Helper: " + integrations.questHelper +
            "; Shortest Path: " + integrations.shortestPath + ".";
        return status + " Open the Quest Helper sidebar and select “" + helperName + "”. " +
            "Another plugin cannot make that final selection through Quest Helper's supported interface.";
    }

    private static Requirements requirements(WikiResult wikiResult, String plannedQuery)
    {
        Requirements requirements = new Requirements();
        StringBuilder text = new StringBuilder();
        if (wikiResult != null)
        {
            List<WikiSource> candidates = new ArrayList<>();
            String page = WikiQueryPlanner.stripSection(plannedQuery);
            String tier = WikiQueryPlanner.achievementDiaryTier(plannedQuery);
            String expected = WikiQueryPlanner.isAchievementDiaryQuery(plannedQuery)
                ? page + " - " + tier + " tasks" : page + " - Requirements";
            for (WikiSource source : wikiResult.getSources())
            {
                if (source.getTitle().equalsIgnoreCase(expected))
                {
                    candidates.clear();
                    candidates.add(source);
                    break;
                }
                if (source.getTitle().endsWith(" - Requirements") ||
                    source.getTitle().matches(".* - (?:Easy|Medium|Hard|Elite) tasks"))
                {
                    candidates.add(source);
                }
            }
            if (candidates.size() == 1)
            {
                text.append(candidates.get(0).getExcerpt()).append('\n');
            }
        }
        Matcher skills = REQUIRED_SKILL.matcher(text);
        while (skills.find())
        {
            String key = normalize(skills.group(2));
            SkillRequirement requirement = new SkillRequirement(skills.group(2),
                Integer.parseInt(skills.group(1)),
                normalize(skills.group(3)).contains("boostable") &&
                    !normalize(skills.group(3)).contains("not boostable"));
            SkillRequirement current = requirements.skills.get(key);
            if (current == null || requirement.level > current.level)
            {
                requirements.skills.put(key, requirement);
            }
        }
        Matcher quests = REQUIRED_QUEST.matcher(text);
        while (quests.find())
        {
            String quest = quests.group(1).replaceAll(
                "(?i)\\s*\\((?:not )?boostable[^)]*\\)\\s*$", "").trim();
            String normalized = normalize(quest);
            if (!normalized.contains("following quests") &&
                !normalized.contains(" or ") && !normalized.contains("one of") &&
                !quest.isEmpty())
            {
                requirements.quests.add(quest);
            }
        }
        addQuestListRequirements(text.toString(), requirements);
        return requirements;
    }

    private static void addQuestListRequirements(String text, Requirements requirements)
    {
        boolean questList = false;
        for (String rawLine : text.split("\\r?\\n"))
        {
            String line = rawLine.replaceFirst("^\\s*-\\s*", "").trim();
            String normalized = normalize(line);
            if (normalized.startsWith("completion of the following quests"))
            {
                questList = true;
                continue;
            }
            if (!questList || line.isEmpty())
            {
                continue;
            }
            if (line.matches("(?i)^\\d{1,3}\\s+(?:" + SKILLS + ")\\b.*") ||
                normalized.startsWith("verified required items"))
            {
                questList = false;
                continue;
            }
            String quest = line.replaceAll(
                "(?i)\\s*\\((?:not )?boostable[^)]*\\)\\s*$", "").trim();
            String candidate = normalize(quest);
            if (!candidate.contains("must be") && !candidate.contains("route to") &&
                !quest.endsWith(".") && !quest.isEmpty())
            {
                requirements.quests.add(quest);
            }
        }
    }

    private static PlayerProgress playerProgress(String playerContext)
    {
        PlayerProgress progress = new PlayerProgress();
        String context = playerContext == null ? "" : playerContext;
        progress.hasSkills = context.contains("- Real skill levels:");
        Matcher skills = PLAYER_SKILL.matcher(context);
        while (skills.find())
        {
            progress.skills.put(normalize(skills.group(1)), Integer.parseInt(skills.group(2)));
        }
        Matcher completed = COMPLETED_QUESTS.matcher(context);
        if (completed.find())
        {
            progress.hasQuests = true;
            for (String quest : completed.group(1).split(",\\s*"))
            {
                progress.completedQuests.add(normalize(quest));
            }
        }
        return progress;
    }

    private static List<String> blockers(Requirements requirements, PlayerProgress progress)
    {
        List<String> blockers = new ArrayList<>();
        if (progress.hasSkills)
        {
            for (SkillRequirement required : requirements.skills.values())
            {
                int current = progress.skills.getOrDefault(normalize(required.name), 1);
                if (current < required.level)
                {
                    blockers.add(required.name + " " + current + "/" + required.level +
                        (required.boostable ? " (boostable)" : ""));
                }
            }
        }
        if (progress.hasQuests)
        {
            for (String required : requirements.quests)
            {
                if (!progress.completedQuests.contains(normalize(required)))
                {
                    blockers.add("Complete " + required);
                }
            }
        }
        return blockers;
    }

    private static IntegrationStatus integrationStatus(String playerContext)
    {
        Matcher status = INTEGRATION_STATUS.matcher(
            playerContext == null ? "" : playerContext);
        return status.find()
            ? new IntegrationStatus(status.group(1).trim(), status.group(2).trim())
            : new IntegrationStatus("status unavailable", "status unavailable");
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static final class Requirements
    {
        private final Map<String, SkillRequirement> skills = new LinkedHashMap<>();
        private final Set<String> quests = new LinkedHashSet<>();

        private boolean hasAny()
        {
            return !skills.isEmpty() || !quests.isEmpty();
        }
    }

    private static final class PlayerProgress
    {
        private final Map<String, Integer> skills = new LinkedHashMap<>();
        private final Set<String> completedQuests = new LinkedHashSet<>();
        private boolean hasSkills;
        private boolean hasQuests;
    }

    private static final class SkillRequirement
    {
        private final String name;
        private final int level;
        private final boolean boostable;

        private SkillRequirement(String name, int level, boolean boostable)
        {
            this.name = name;
            this.level = level;
            this.boostable = boostable;
        }
    }

    private static final class IntegrationStatus
    {
        private final String questHelper;
        private final String shortestPath;

        private IntegrationStatus(String questHelper, String shortestPath)
        {
            this.questHelper = questHelper;
            this.shortestPath = shortestPath;
        }
    }
}
