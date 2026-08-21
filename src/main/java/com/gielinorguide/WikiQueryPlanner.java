package com.gielinorguide;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WikiQueryPlanner
{
    private static final List<String> SKILLS = Arrays.asList(
        "attack", "strength", "defence", "ranged", "prayer", "magic",
        "runecraft", "construction", "hitpoints", "agility", "herblore",
        "thieving", "crafting", "fletching", "slayer", "hunter", "mining",
        "smithing", "fishing", "cooking", "firemaking", "woodcutting",
        "farming", "sailing");
    private static final Pattern ACQUISITION = Pattern.compile(
        "(?i)\\b(?:how|where)\\b.{0,24}?\\b(?:get|obtain|acquire|make|create|find|buy)\\b\\s+(.+)$");
    private static final Pattern UNLOCK = Pattern.compile(
        "(?i)\\bhow\\b.{0,24}?\\bunlock\\b\\s+(.+)$");
    private static final Pattern CHARGE_DIRECT = Pattern.compile(
        "(?i)\\b(?:charge|recharge|refill)\\b\\s+(?:up\\s+)?(?:(?:my|the|a|an)\\s+)?(.+)$");
    private static final Pattern CHARGES_FOR = Pattern.compile(
        "(?i)\\b(?:charges?|charging|recharging|refilling)\\b.{0,35}?" +
            "\\b(?:for|to|on|into)\\s+(?:(?:my|the|a|an)\\s+)?(.+)$");
    private static final Pattern QUEST_ACTION = Pattern.compile(
        "(?i)^(?:let'?s do|walk me through|help me (?:do|start|complete|finish)|" +
            "how (?:do|can|should) i (?:do|start|complete|finish))\\s+(?:the\\s+)?" +
            "(.+?)\\s+quest[?!.]*$");
    private static final Pattern QUEST_GUIDE = Pattern.compile(
        "(?i)^(?:give me\\s+)?(?:a\\s+)?(?:guide|walkthrough)(?:\\s+(?:for|to|of|on))?" +
            "\\s+(?:the\\s+)?(.+?)\\s+quest[?!.]*$");
    private static final Pattern GOAL_WALKTHROUGH = Pattern.compile(
        "(?i)^(?:walk me through|give me\\s+(?:a\\s+)?(?:guide|walkthrough)(?:\\s+(?:for|to|on))?)" +
            "\\s+(?:getting|obtaining|acquiring|making|creating|crafting|building|unlocking)" +
            "\\s+(.+?)[?!.]*$");
    private static final Pattern OPTIMIZED_GOAL = Pattern.compile(
        "(?i)^(?:what(?:'s|s| is)\\s+)?(?:the\\s+)?" +
            "(?:best|easiest|simplest|fastest|quickest|cheapest)\\s+way\\s+to\\s+" +
            "(.+?)[?!.]*$");
    private static final Pattern HELP_GOAL = Pattern.compile(
        "(?i)^(?:please\\s+)?(?:help me|can you help me)\\s+(?:to\\s+)?" +
            "(?:do|with|finish|complete|start|continue|prepare for|kill|fight|beat|defeat|" +
            "get to|go to|travel to|reach|get|obtain|acquire|make|create|craft|build|buy|" +
            "unlock|farm)\\s+(.+?)[?!.]*$");
    private static final Pattern DIARY_TIER = Pattern.compile(
        "(?i)\\b(easy|medium|hard|elite)\\b");
    private static final Map<String, String> DIARY_AREAS = diaryAreas();

    private WikiQueryPlanner()
    {
    }

    public static String plan(String question)
    {
        String compact = question == null ? "" : question.replace('\u2019', '\'')
            .replaceAll("\\s+", " ").trim();
        String normalized = normalize(compact);

        String diaryPage = achievementDiaryPage(compact);
        if (diaryPage != null)
        {
            return diaryPage;
        }

        // A specifically named master is stronger intent than the generic
        // phrase "Slayer master" elsewhere in the same question.
        if (containsPhrase(normalized, "mortimer"))
        {
            return "Mortimer";
        }

        String equipmentPage = genericEquipmentPage(normalized);
        if (equipmentPage != null)
        {
            return equipmentPage;
        }

        String chargingSubject = chargingSubject(compact);
        if (chargingSubject != null)
        {
            return WikiPageCatalog.canonicalizeSubject(chargingSubject);
        }

        if (isTrainingQuestion(normalized))
        {
            for (String skill : SKILLS)
            {
                if (containsPhrase(normalized, skill) ||
                    ("runecraft".equals(skill) && containsPhrase(normalized, "runecrafting")) ||
                    ("ranged".equals(skill) && containsPhrase(normalized, "range")) ||
                    ("defence".equals(skill) && containsPhrase(normalized, "defense")))
                {
                    return capitalize(skill) + " training";
                }
            }
        }

        Optional<String> catalogPage = WikiPageCatalog.matchQuestion(compact);
        if (catalogPage.isPresent())
        {
            String page = catalogPage.get();
            return isStrategyQuestion(normalized) && WikiPageCatalog.hasStrategyPage(page)
                ? WikiPageCatalog.strategyPage(page) : page;
        }

        String questSubject = questWalkthroughSubject(compact);
        if (questSubject != null)
        {
            return WikiPageCatalog.canonicalizeSubject(questSubject);
        }

        String optimizedGoalSubject = matchedGoalSubject(OPTIMIZED_GOAL, compact, true);
        if (optimizedGoalSubject != null)
        {
            return optimizedGoalSubject;
        }

        String helpGoalSubject = matchedGoalSubject(HELP_GOAL, compact, false);
        if (helpGoalSubject != null)
        {
            return helpGoalSubject;
        }

        Matcher goalWalkthrough = GOAL_WALKTHROUGH.matcher(compact);
        if (goalWalkthrough.find())
        {
            return cleanSubject(goalWalkthrough.group(1));
        }

        Matcher acquisition = ACQUISITION.matcher(compact);
        if (acquisition.find())
        {
            return cleanSubject(acquisition.group(1));
        }
        Matcher unlock = UNLOCK.matcher(compact);
        if (unlock.find())
        {
            return cleanSubject(unlock.group(1));
        }
        return compact;
    }

    static boolean isCanonicalPageQuery(String query)
    {
        if (isAchievementDiaryQuery(query))
        {
            return true;
        }
        if (query != null && query.toLowerCase(Locale.ENGLISH).startsWith("slayer task/"))
        {
            return true;
        }
        if (WikiPageCatalog.isCanonicalPage(query))
        {
            return true;
        }
        String normalized = normalize(query);
        for (String skill : SKILLS)
        {
            if (normalized.equals(skill + " training"))
            {
                return true;
            }
        }
        return false;
    }

    static boolean isAcquisitionQuestion(String question)
    {
        String normalized = normalize(question);
        return !normalized.matches(".*\\bget to\\b.*") &&
            (normalized.matches(".*\\b(?:get|getting|obtain|obtaining|acquire|acquiring|make|making|" +
                    "create|creating|craft|crafting|build|building|buy|unlock|unlocking)\\b.*") ||
                normalized.matches(".*\\bwhat drops\\b.*") ||
                normalized.matches(".*\\bwhere.+(?:from|drop)\\b.*"));
    }

    static boolean isGoalWalkthroughQuestion(String question)
    {
        return question != null && GOAL_WALKTHROUGH.matcher(
            question.replace('\u2019', '\'').replaceAll("\\s+", " ").trim()).find();
    }

    static boolean isReferentialFollowUp(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:those|them|these)\\b.*") ||
            normalized.matches(".*\\bfor (?:that|this)$") ||
            normalized.matches(".*\\b(?:this|next|remaining) (?:achievement )?(?:diary )?tasks?\\b.*") ||
            normalized.matches(".*\\b(?:those|these) (?:pieces|items|components|ingredients)\\b.*") ||
            normalized.matches(".*\\b(?:each|every) (?:piece|item|component|ingredient|one)\\b.*") ||
            normalized.matches("^(?:and )?(?:what|where|how|which|why)\\b.*\\b(?:it|that one)\\b.*") ||
            normalized.matches("^(?:and )?which\\b.*\\bshould i\\b.*\\b(?:first|next)$") ||
            normalized.matches("^(?:and )?what should i (?:do|work on) (?:first|next)$") ||
            normalized.matches("^(?:please )?(?:can you )?help me (?:do|with|finish|complete|start|continue) " +
                "(?:this|that|it|this one|that one)$") ||
            normalized.matches("^(?:what(?: s|s| is) )?(?:the )?(?:best|easiest|simplest|fastest|quickest|cheapest) " +
                "way to (?:do|finish|complete|continue) (?:this|that|it|this one|that one)$") ||
            normalized.matches("^(?:please )?walk me through (?:this|that|it|this one|that one)$") ||
            normalized.matches("^how (?:do|can|should) i (?:do|finish|complete|continue) " +
                "(?:this|that|it|this one|that one)$");
    }

    static boolean isGoalAssistanceQuestion(String question)
    {
        String compact = question == null ? "" : question.replace('\u2019', '\'')
            .replaceAll("\\s+", " ").trim();
        return OPTIMIZED_GOAL.matcher(compact).find() || HELP_GOAL.matcher(compact).find();
    }

    static boolean isPurposeQuestion(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\bwhat (?:is|are).+\\bfor\\b.*") ||
            normalized.matches(".*\\bwhat.+\\bused for\\b.*") ||
            normalized.matches(".*\\bhow (?:do|can|should) i use\\b.*") ||
            normalized.matches(".*\\bwhy (?:do|would|should) i (?:want|need|keep|use)\\b.*") ||
            normalized.matches(".*\\bshould i keep\\b.*") ||
            normalized.matches(".*\\bwhat can i do with\\b.*");
    }

    static boolean isChargingQuestion(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:charge|charges|charging|recharge|recharging|" +
            "refill|refilling)\\b.*");
    }

    static boolean isComparisonQuestion(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:best|easiest|simplest|fastest|quickest|cheapest|lowest effort|least effort)\\b.*") &&
            !isTrainingQuestion(normalized) &&
            !normalized.matches(".*\\b(?:route|travel|get to|go to|reach)\\b.*");
    }

    static boolean isQuestRequirementQuestion(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:quest|requirements?|reqs?|skills?|stats?|levels?)\\b.*") &&
            normalized.matches(".*\\b(?:need|require|requirements?|reqs?|skills?|stats?|levels?|ready|start|complete|finish)\\b.*");
    }

    static boolean isQuestReadinessQuestion(String question, String plannedQuery)
    {
        if (!WikiPageCatalog.isQuestPage(plannedQuery))
        {
            return false;
        }
        String normalized = normalize(question);
        boolean readinessLanguage = normalized.matches(
            ".*\\b(?:ready|prepare|preparing|preparation|requirements?|reqs?|need|missing|" +
                "before|first|work on|train|training)\\b.*");
        boolean broadGuidance = normalized.matches(
            ".*\\bwhat should i do (?:for|about|with)\\b.*");
        return (readinessLanguage || broadGuidance) &&
            !isQuestWalkthroughQuestion(question, plannedQuery);
    }

    static boolean isQuestWalkthroughQuestion(String question, String plannedQuery)
    {
        if (!WikiPageCatalog.isQuestPage(plannedQuery) &&
            questWalkthroughSubject(question) == null)
        {
            return false;
        }
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:walkthrough|guide|start|begin|complete|finish)\\b.*") ||
            normalized.matches(".*\\bwalk me through\\b.*") ||
            normalized.matches(".*\\b(?:lets|let s) do\\b.*") ||
            normalized.matches(".*\\bhow (?:do|can|should) i (?:do|start|complete|finish)\\b.*") ||
            normalized.matches(".*\\bhelp me (?:do|with|start|complete|finish)\\b.*");
    }

    static boolean isAchievementDiaryQuestion(String question, String plannedQuery)
    {
        return isAchievementDiaryQuery(plannedQuery) || achievementDiaryPage(question) != null;
    }

    static boolean isAchievementDiaryWalkthroughQuestion(String question,
        String plannedQuery)
    {
        if (!isAchievementDiaryQuestion(question, plannedQuery))
        {
            return false;
        }
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:walkthrough|guide|help|start|begin|do|complete|finish|next)\\b.*") ||
            normalized.matches(".*\\bwalk me through\\b.*");
    }

    static boolean isAchievementDiaryQuery(String query)
    {
        String title = stripSection(query);
        return "Achievement Diary".equalsIgnoreCase(title) ||
            title.toLowerCase(Locale.ENGLISH).endsWith(" diary");
    }

    static String achievementDiaryTier(String questionOrQuery)
    {
        if (questionOrQuery == null)
        {
            return "";
        }
        int anchor = questionOrQuery.indexOf('#');
        String value = anchor >= 0 ? questionOrQuery.substring(anchor + 1) : questionOrQuery;
        Matcher matcher = DIARY_TIER.matcher(value);
        return matcher.find() ? capitalize(matcher.group(1).toLowerCase(Locale.ENGLISH)) : "";
    }

    static String achievementDiaryHelperName(String query)
    {
        String title = stripSection(query);
        String tier = achievementDiaryTier(query);
        if ("Achievement Diary".equalsIgnoreCase(title))
        {
            return tier.isEmpty() ? "an achievement diary" : tier + " achievement diaries";
        }
        String area = title.replaceFirst("(?i)\\s+Diary$", "");
        return tier.isEmpty() ? area + " achievement diary" : area + " " + tier;
    }

    static String stripSection(String query)
    {
        if (query == null)
        {
            return "";
        }
        int anchor = query.indexOf('#');
        return (anchor < 0 ? query : query.substring(0, anchor)).trim();
    }

    private static String questWalkthroughSubject(String question)
    {
        String compact = question == null ? "" : question.replace('\u2019', '\'')
            .replaceAll("\\s+", " ").trim();
        for (Pattern pattern : Arrays.asList(QUEST_ACTION, QUEST_GUIDE))
        {
            Matcher matcher = pattern.matcher(compact);
            if (matcher.find())
            {
                return matcher.group(1).trim();
            }
        }
        return null;
    }

    static boolean isSkillTrainingQuestion(String question)
    {
        return isTrainingQuestion(normalize(question));
    }

    static boolean isAccessQuestion(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:get to|get there|go to|go there|route there|" +
            "directions there|reach|enter|entrance|access|shortcut|shortcuts|unlock|" +
            "unlocked|grapple)\\b.*");
    }

    static boolean isContextualSubjectFollowUp(String question)
    {
        String normalized = normalize(question);
        return isReferentialFollowUp(question) ||
            normalized.matches(".*\\b(?:this|that|these|those)\\s+(?:[a-z0-9]+\\s+){0,3}" +
            "(?:shortcut|shortcuts|item|items|quest|quests|route|routes|option|options|" +
            "method|methods|teleport|teleports|spell|spells|prayer|prayers|weapon|weapons|" +
            "armour|armor|gear|boss|monster|location|requirement|skill)\\b.*");
    }

    static boolean needsSemanticPlanning(String question, String plannedQuery)
    {
        if (question == null || question.trim().split("\\s+").length < 3)
        {
            return false;
        }
        if (isContextualSubjectFollowUp(question))
        {
            return true;
        }
        if (isGoalAssistanceQuestion(question) &&
            normalize(question).equals(normalize(plannedQuery)))
        {
            return true;
        }
        if (isAcquisitionQuestion(question) || isPurposeQuestion(question) ||
            isChargingQuestion(question) ||
            isComparisonQuestion(question) || isQuestRequirementQuestion(question) ||
            isQuestReadinessQuestion(question, plannedQuery) ||
            isQuestWalkthroughQuestion(question, plannedQuery) ||
            isAchievementDiaryQuestion(question, plannedQuery) ||
            isSkillTrainingQuestion(question) || isSlayerProgressionQuery(plannedQuery) ||
            (plannedQuery != null && plannedQuery.toLowerCase(Locale.ENGLISH)
                .startsWith("slayer task/")))
        {
            return false;
        }
        return true;
    }

    static boolean isSlayerProgressionQuery(String query)
    {
        return "Slayer Master".equals(query) || "Slayer reward point".equals(query) ||
            "Slayer training".equals(query) || "Slayer helmet".equals(query) ||
            "Mortimer".equals(query);
    }

    static boolean isSemanticQuerySupportedByQuestion(String question, String query)
    {
        String normalizedQuestion = normalize(question);
        String normalizedQuery = normalize(query);
        if (normalizedQuestion.isEmpty() || normalizedQuery.isEmpty())
        {
            return false;
        }
        if (containsPhrase(normalizedQuestion, normalizedQuery))
        {
            return true;
        }
        for (String word : normalizedQuery.split(" "))
        {
            if (word.length() >= 3 &&
                !word.matches("guide|guides|strategy|strategies|training|quest|quests|" +
                    "old|school|runescape|osrs|wiki|page|the|and|for|from|with") &&
                containsPhrase(normalizedQuestion, word))
            {
                return true;
            }
        }
        return false;
    }

    static boolean isSemanticQuerySupportedByConversation(String question,
        List<GuideMessage> history, String query)
    {
        if (isSemanticQuerySupportedByQuestion(question, query))
        {
            return true;
        }
        if (!isContextualSubjectFollowUp(question))
        {
            return false;
        }
        int start = Math.max(0, history.size() - 6);
        for (int i = history.size() - 1; i >= start; i--)
        {
            if (isSemanticQuerySupportedByQuestion(history.get(i).getText(), query))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isTrainingQuestion(String normalized)
    {
        return normalized.matches(".*\\b(?:level|lvl|train|training|xp|experience)\\b.*") &&
            (normalized.matches(".*\\b(?:best|fastest|quickest|cheapest|afk|efficient|way|method)\\b.*") ||
                normalized.matches(".*\\b(?:level|lvl|train)\\b.*"));
    }

    private static String cleanSubject(String value)
    {
        String subject = value.replaceAll("[?!.]+$", "").trim()
            .replaceFirst("(?i)^(?:a|an|the|my)\\s+", "")
            .replaceFirst("(?i)\\s+(?:in|on)\\s+(?:old school runescape|osrs)\\s*$", "")
            .trim();
        return WikiPageCatalog.canonicalizeSubject(subject);
    }

    private static String matchedGoalSubject(Pattern pattern, String question,
        boolean stripAction)
    {
        Matcher matcher = pattern.matcher(question);
        if (!matcher.find())
        {
            return null;
        }
        String value = matcher.group(1).trim();
        if (stripAction)
        {
            value = value.replaceFirst(
                "(?i)^(?:prepare for|get to|go to|travel to|do|finish|complete|start|continue|" +
                    "kill|fight|beat|defeat|reach|get|obtain|acquire|make|create|craft|build|" +
                    "buy|unlock|farm)\\s+(?:the\\s+)?", "");
        }
        String normalized = normalize(value);
        if (normalized.matches("(?:this|that|it|this one|that one)"))
        {
            return null;
        }
        return cleanSubject(value);
    }

    private static String chargingSubject(String question)
    {
        for (Pattern pattern : Arrays.asList(CHARGE_DIRECT, CHARGES_FOR))
        {
            Matcher matcher = pattern.matcher(question);
            if (matcher.find())
            {
                return cleanSubject(matcher.group(1));
            }
        }
        return null;
    }

    private static String achievementDiaryPage(String question)
    {
        String normalized = normalize(question);
        boolean diaryLanguage = normalized.matches(".*\\b(?:achievement )?diar(?:y|ies)\\b.*");
        boolean taskSetLanguage = DIARY_TIER.matcher(normalized).find() &&
            normalized.matches(".*\\b(?:task|tasks|set)\\b.*");
        if (!diaryLanguage && !taskSetLanguage)
        {
            return null;
        }

        String areaPage = null;
        int longest = -1;
        for (Map.Entry<String, String> entry : DIARY_AREAS.entrySet())
        {
            if (containsPhrase(normalized, entry.getKey()) && entry.getKey().length() > longest)
            {
                areaPage = entry.getValue() + " Diary";
                longest = entry.getKey().length();
            }
        }
        String page = areaPage == null ? "Achievement Diary" : areaPage;
        if (areaPage == null && normalized.matches(".*\\b(?:this|a|the|one) " +
            "(?:achievement )?diary task\\b.*"))
        {
            return null;
        }
        String tier = achievementDiaryTier(question);
        return tier.isEmpty() ? page : page + "#" + tier;
    }

    private static Map<String, String> diaryAreas()
    {
        Map<String, String> areas = new LinkedHashMap<>();
        areas.put("ardougne", "Ardougne");
        areas.put("ardy", "Ardougne");
        areas.put("desert", "Desert");
        areas.put("falador", "Falador");
        areas.put("fally", "Falador");
        areas.put("fremennik province", "Fremennik");
        areas.put("fremennik", "Fremennik");
        areas.put("kandarin", "Kandarin");
        areas.put("karamja", "Karamja");
        areas.put("kourend and kebos", "Kourend & Kebos");
        areas.put("kourend kebos", "Kourend & Kebos");
        areas.put("kourend", "Kourend & Kebos");
        areas.put("lumbridge and draynor", "Lumbridge & Draynor");
        areas.put("lumbridge draynor", "Lumbridge & Draynor");
        areas.put("lumbridge", "Lumbridge & Draynor");
        areas.put("lumby", "Lumbridge & Draynor");
        areas.put("morytania", "Morytania");
        areas.put("varrock", "Varrock");
        areas.put("western provinces", "Western Provinces");
        areas.put("western", "Western Provinces");
        areas.put("wilderness", "Wilderness");
        areas.put("wildy", "Wilderness");
        return areas;
    }

    private static boolean isStrategyQuestion(String normalized)
    {
        return normalized.matches(".*\\b(?:kill|fight|beat|defeat|boss|gear|setup|strategy|mechanics|" +
            "prepare|preparation|prep|ready|requirements?)\\b.*") ||
            normalized.matches(".*\\bwhat (?:do|would) i need\\b.*") ||
            normalized.matches(".*\\bwhat should i do\\b.*\\b(?:raid|content)\\b.*");
    }

    private static String genericEquipmentPage(String normalized)
    {
        if (!normalized.matches(".*\\b(?:gear|armour|armor|equipment|setup)\\b.*"))
        {
            return null;
        }
        if (normalized.matches(".*\\b(?:magic|mage)\\b.*"))
        {
            return "Armour/Magic armour";
        }
        if (normalized.matches(".*\\b(?:ranged|range)\\b.*"))
        {
            return "Armour/Ranged armour";
        }
        if (normalized.matches(".*\\b(?:melee|strength|attack)\\b.*"))
        {
            return "Armour/Melee armour";
        }
        return null;
    }

    private static boolean containsPhrase(String text, String phrase)
    {
        return Pattern.compile("(^| )" + Pattern.quote(phrase) + "( |$)")
            .matcher(text).find();
    }

    private static String capitalize(String value)
    {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static String normalize(String value)
    {
        return value.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
