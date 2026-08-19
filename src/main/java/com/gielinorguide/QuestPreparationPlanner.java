package com.gielinorguide;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Selects bounded training evidence for the player's missing quest skills. */
final class QuestPreparationPlanner
{
    private static final int MAX_TRAINING_GUIDES = 6;
    private static final String SKILLS =
        "Attack|Strength|Defence|Ranged|Prayer|Magic|Runecraft|Construction|" +
        "Hitpoints|Agility|Herblore|Thieving|Crafting|Fletching|Slayer|Hunter|" +
        "Mining|Smithing|Fishing|Cooking|Firemaking|Woodcutting|Farming|Sailing";
    private static final Pattern REQUIRED_SKILL = Pattern.compile(
        "(?im)^\\s*-\\s*(\\d{1,3})\\s+(" + SKILLS + ")\\b");
    private static final Pattern PLAYER_SKILL = Pattern.compile(
        "(?i)\\b(" + SKILLS + ")\\s+(\\d{1,3})\\s*\\(");

    private QuestPreparationPlanner()
    {
    }

    static List<String> missingTrainingPages(WikiResult wikiResult, String playerContext)
    {
        Map<String, Integer> levels = playerLevels(playerContext);
        List<String> pages = new ArrayList<>();
        if (levels.isEmpty() || wikiResult == null)
        {
            return pages;
        }
        for (WikiSource source : wikiResult.getSources())
        {
            if (!source.getTitle().endsWith(" - Requirements") &&
                !source.getTitle().matches(".* - (?:Easy|Medium|Hard|Elite) tasks"))
            {
                continue;
            }
            Matcher requirements = REQUIRED_SKILL.matcher(source.getExcerpt());
            while (requirements.find() && pages.size() < MAX_TRAINING_GUIDES)
            {
                String skill = requirements.group(2);
                int required = Integer.parseInt(requirements.group(1));
                if (levels.getOrDefault(normalize(skill), 1) < required)
                {
                    String page = skill + " training";
                    if (!pages.contains(page))
                    {
                        pages.add(page);
                    }
                }
            }
        }
        return pages;
    }

    private static Map<String, Integer> playerLevels(String playerContext)
    {
        Map<String, Integer> levels = new LinkedHashMap<>();
        Matcher skills = PLAYER_SKILL.matcher(playerContext == null ? "" : playerContext);
        while (skills.find())
        {
            levels.put(normalize(skills.group(1)), Integer.parseInt(skills.group(2)));
        }
        return levels;
    }

    private static String normalize(String value)
    {
        return value.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
