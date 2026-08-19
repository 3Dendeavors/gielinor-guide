package com.gielinorguide;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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

    private WikiQueryPlanner()
    {
    }

    public static String plan(String question)
    {
        String compact = question == null ? "" : question.replace('\u2019', '\'')
            .replaceAll("\\s+", " ").trim();
        String normalized = normalize(compact);

        String equipmentPage = genericEquipmentPage(normalized);
        if (equipmentPage != null)
        {
            return equipmentPage;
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
            (normalized.matches(".*\\b(?:get|obtain|acquire|make|create|craft|build|buy)\\b.*") ||
                normalized.matches(".*\\bwhat drops\\b.*") ||
                normalized.matches(".*\\bwhere.+(?:from|drop)\\b.*"));
    }

    static boolean isReferentialFollowUp(String question)
    {
        String normalized = normalize(question);
        return normalized.matches(".*\\b(?:those|them|these)\\b.*") ||
            normalized.matches(".*\\b(?:those|these) (?:pieces|items|components|ingredients)\\b.*") ||
            normalized.matches(".*\\b(?:each|every) (?:piece|item|component|ingredient|one)\\b.*") ||
            normalized.matches("^(?:and )?(?:what|where|how|which|why)\\b.*\\b(?:it|that one)\\b.*");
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

    private static boolean isStrategyQuestion(String normalized)
    {
        return normalized.matches(".*\\b(?:kill|fight|beat|defeat|boss|gear|setup|strategy|mechanics)\\b.*");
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
