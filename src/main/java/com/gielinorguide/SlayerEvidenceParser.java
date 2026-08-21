package com.gielinorguide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts trusted task context and Wiki excerpts into typed Slayer facts. */
final class SlayerEvidenceParser
{
    private static final Pattern CONTEXT_FIELD = Pattern.compile(
        "(?im)^-\\s*(Task|Remaining|Assigned area|Equipment):\\s*(.+)$");
    private static final Pattern EVIDENCE_FIELD = Pattern.compile(
        "(?im)^-\\s*(attack style|attributes|elemental weakness|" +
            "elemental weakness bonus|Defence level|Magic level|stab defence|" +
            "slash defence|crush defence|magic defence|light ranged defence|" +
            "standard ranged defence|heavy ranged defence):\\s*(.+)$");
    private static final Pattern REQUIRED_ITEMS = Pattern.compile(
        "(?i)\\b(?:an?\\s+)?([a-z][a-z '()-]{1,35}(?:\\s+or\\s+[a-z][a-z '()-]{1,35})?)\\s+is required\\b");
    private static final Pattern MANDATORY_ALTERNATIVES = Pattern.compile(
        "(?i)\\bmaking\\s+(?:an?\\s+)?([a-z][a-z '()-]{1,35}?)\\s+mandatory\\s+" +
            "if\\s+not\\s+using\\s+(?:an?\\s+)?([a-z][a-z '()-]{1,35}?)(?=[.,;]|$)");
    private static final Pattern RECOMMENDED_TARGET = Pattern.compile(
        "(?i)\\brecommended to (?:kill|fight|attack)\\s+(?:an?\\s+)?" +
            "([a-z][a-z '-]{1,45}?)(?=\\s+(?:at|in|inside|for|because|with|using)\\b|[.,;]|$)");
    private static final Pattern FAIRY_RING_CODE = Pattern.compile(
        "(?i)\\bfairy ring(?: code)?\\s+([a-z]{3})\\b");
    private static final Pattern PROTECTION_PRAYER = Pattern.compile(
        "(?i)\\bProtect from (Melee|Magic|Missiles)\\b");
    private static final Pattern LEVEL_VARIANT = Pattern.compile(
        "(?i)\\blevel\\s+([0-9]+)\\b");
    private static final Pattern CANNONBALL_COUNT = Pattern.compile(
        "(?i)\\b(?:steel\\s+)?cannonballs?\\s+x?([0-9][0-9,]*)\\b");
    private static final Pattern NUMBER = Pattern.compile("\\b[0-9][0-9,]*\\b");

    private SlayerEvidenceParser()
    {
    }

    static SlayerFacts parse(String playerContext, WikiResult wikiResult,
        List<VerifiedLocation> destinations)
    {
        SlayerFacts facts = new SlayerFacts(destinations);
        parsePlayerContext(playerContext, facts);
        String grounding = wikiResult == null ? "" : wikiResult.asGroundingText();
        parseEvidenceFields(grounding, facts);
        parseEvidenceSentences(grounding, facts);
        String normalizedGrounding = normalize(grounding);
        facts.hasZeroDamageMetalDragonPlan =
            normalize(facts.task).contains("metal dragons") &&
                normalize(facts.recommendedTarget).contains("bronze dragon") &&
                normalizedGrounding.contains("super antifire") &&
                normalizedGrounding.contains("complete protection") &&
                normalizedGrounding.contains("all damage") &&
                normalizedGrounding.contains("anti dragon shield") &&
                normalizedGrounding.contains("antifire potion");
        return facts;
    }

    private static void parsePlayerContext(String playerContext, SlayerFacts facts)
    {
        String contextText = playerContext == null ? "" : playerContext;
        Matcher context = CONTEXT_FIELD.matcher(contextText);
        while (context.find())
        {
            String name = context.group(1).toLowerCase(Locale.ENGLISH);
            String value = context.group(2).trim();
            if ("task".equals(name))
            {
                facts.task = value;
            }
            else if ("remaining".equals(name))
            {
                facts.remaining = value;
            }
            else if ("assigned area".equals(name))
            {
                facts.assignedArea = value;
            }
            else if ("equipment".equals(name))
            {
                facts.equipment = value;
            }
        }
        Matcher cannonballs = CANNONBALL_COUNT.matcher(contextText);
        if (cannonballs.find())
        {
            facts.cannonballCount = cannonballs.group(1);
        }
    }

    private static void parseEvidenceFields(String grounding, SlayerFacts facts)
    {
        Matcher evidence = EVIDENCE_FIELD.matcher(grounding);
        while (evidence.find())
        {
            String name = evidence.group(1).toLowerCase(Locale.ENGLISH);
            String value = evidence.group(2).trim();
            if ("attack style".equals(name))
            {
                facts.attackStyle = value;
            }
            else if ("elemental weakness".equals(name))
            {
                facts.weakness = value;
            }
            else if ("elemental weakness bonus".equals(name))
            {
                facts.weaknessBonus = value;
            }
            else if ("attributes".equals(name))
            {
                facts.attributes = value;
            }
            else if ("defence level".equals(name))
            {
                facts.defenceLevel = value;
            }
            else if ("magic level".equals(name))
            {
                facts.magicLevel = value;
            }
            else if ("stab defence".equals(name))
            {
                facts.stabDefence = value;
            }
            else if ("slash defence".equals(name))
            {
                facts.slashDefence = value;
            }
            else if ("crush defence".equals(name))
            {
                facts.crushDefence = value;
            }
            else if ("magic defence".equals(name))
            {
                facts.magicDefence = value;
            }
            else if ("light ranged defence".equals(name))
            {
                facts.lightRangedDefence = value;
            }
            else if ("standard ranged defence".equals(name))
            {
                facts.standardRangedDefence = value;
            }
            else if ("heavy ranged defence".equals(name))
            {
                facts.heavyRangedDefence = value;
            }
        }
    }

    private static void parseEvidenceSentences(String grounding, SlayerFacts facts)
    {
        for (String sentence : sentences(grounding))
        {
            parseSentence(sentence, facts);
        }
    }

    private static void parseSentence(String sentence, SlayerFacts facts)
    {
        String lower = normalize(sentence);
        parseRequiredItems(sentence, lower, facts);
        parseTargetRecommendation(sentence, facts);
        parseProtectionPrayer(sentence, lower, facts);
        parseUtilityAndLocation(sentence, lower, facts);
        parseAccess(sentence, lower, facts);
        parseTravel(sentence, lower, facts);
        parseOffence(sentence, lower, facts);
        parseCannonAndVariant(sentence, lower, facts);
    }

    private static void parseRequiredItems(String sentence, String lower, SlayerFacts facts)
    {
        if (!facts.requiredSentence.isEmpty() ||
            (!lower.contains(" is required") && !lower.contains(" mandatory")))
        {
            return;
        }
        facts.requiredSentence = sentence;
        Matcher required = REQUIRED_ITEMS.matcher(sentence);
        if (required.find())
        {
            String items = required.group(1).replaceFirst("(?i)^an?\\s+", "");
            for (String item : items.split("(?i)\\s+or\\s+"))
            {
                facts.requiredItems.add(item.trim());
            }
            return;
        }
        Matcher alternatives = MANDATORY_ALTERNATIVES.matcher(sentence);
        if (alternatives.find())
        {
            facts.requiredItems.add(alternatives.group(1).trim());
            facts.requiredItems.add(alternatives.group(2).trim());
        }
    }

    private static void parseTargetRecommendation(String sentence, SlayerFacts facts)
    {
        if (!facts.targetRecommendationSentence.isEmpty())
        {
            return;
        }
        Matcher recommendation = RECOMMENDED_TARGET.matcher(sentence);
        if (recommendation.find())
        {
            facts.targetRecommendationSentence = sentence;
            facts.recommendedTarget = recommendation.group(1).trim();
        }
    }

    private static void parseProtectionPrayer(String sentence, String lower, SlayerFacts facts)
    {
        if (!facts.protectionPrayerSentence.isEmpty() || !isPositiveProtectionPrayer(lower))
        {
            return;
        }
        facts.protectionPrayerSentence = sentence;
        Matcher prayer = PROTECTION_PRAYER.matcher(sentence);
        if (prayer.find())
        {
            facts.protectionPrayer = prayer.group();
        }
    }

    private static void parseUtilityAndLocation(String sentence, String lower,
        SlayerFacts facts)
    {
        if (facts.usefulSupplySentence.isEmpty() &&
            (lower.contains("herb sack") || lower.contains("seed box") ||
                lower.contains("emergency teleport") || lower.contains("bring food")))
        {
            facts.usefulSupplySentence = sentence;
        }
        if (facts.locationSentence.isEmpty() &&
            (lower.contains(" found in ") || lower.contains(" located in ") ||
                lower.startsWith("found in ") || lower.startsWith("located in ")))
        {
            facts.locationSentence = sentence;
        }
        if (facts.riskSentence.isEmpty() &&
            (lower.contains(" wilderness") || lower.contains("player killer")))
        {
            facts.riskSentence = sentence;
        }
    }

    private static void parseAccess(String sentence, String lower, SlayerFacts facts)
    {
        boolean access = lower.contains("monkey bars") ||
            lower.contains("requires") && lower.contains("agility") ||
            lower.contains("needed if entering") || lower.contains("entry fee") ||
            lower.contains("coins entry") || lower.contains("one time fee");
        if (facts.accessSentences.size() >= 2 || !access)
        {
            return;
        }
        addSentenceIfMissing(facts.accessSentences, sentence, 2);
        addAnchorIfPresent(facts.accessAnchors, lower, "axe");
        addAnchorIfPresent(facts.accessAnchors, lower, "monkey bars");
        addAnchorIfPresent(facts.accessAnchors, lower, "agility");
        if (lower.contains("coins entry"))
        {
            Matcher amount = NUMBER.matcher(sentence);
            if (amount.find())
            {
                addValueIfMissing(facts.accessAnchors, amount.group());
            }
        }
    }

    private static void parseTravel(String sentence, String lower, SlayerFacts facts)
    {
        if (!facts.travelSentence.isEmpty() ||
            !(lower.contains("fairy ring") || lower.contains("teleport to") ||
                lower.startsWith("teleport") || lower.contains(" ship to ") ||
                lower.contains(" walk to ") || lower.contains(" run to ")))
        {
            return;
        }
        facts.travelSentence = sentence;
        Matcher fairyRing = FAIRY_RING_CODE.matcher(sentence);
        if (fairyRing.find())
        {
            facts.travelAnchor = fairyRing.group(1);
        }
    }

    private static void parseOffence(String sentence, String lower, SlayerFacts facts)
    {
        if (facts.offensiveStyleSentence.isEmpty() && !lower.contains("protect from") &&
            (lower.contains("weakest to") || lower.contains("weak against") ||
                lower.contains("recommended to use") &&
                    (lower.contains("weapon") || lower.contains("magic") ||
                        lower.contains("ranged") || lower.contains("melee"))))
        {
            facts.offensiveStyleSentence = sentence;
            addOffensiveAnchors(facts.offensiveAnchors, lower);
        }
        if (facts.beneficialGearSentence.isEmpty() && lower.contains("susceptible to") &&
            (lower.contains("weapon") || lower.contains("dragon hunter")))
        {
            facts.beneficialGearSentence = sentence;
            addOffensiveAnchors(facts.offensiveAnchors, lower);
        }
        if (facts.combatAdviceSentence.isEmpty() && lower.contains("recommended to use") &&
            (lower.contains("weapon") || lower.contains("magic")))
        {
            facts.combatAdviceSentence = sentence;
        }
    }

    private static void parseCannonAndVariant(String sentence, String lower,
        SlayerFacts facts)
    {
        if (isCannonSentence(lower) &&
            (facts.cannonSentence.isEmpty() ||
                containsNormalizedPhrase(lower, normalize(facts.assignedArea))))
        {
            facts.cannonSentence = sentence;
        }
        if (facts.xpPriorityVariant.isEmpty() &&
            (lower.contains("maximum xp") || lower.contains("more xp") ||
                lower.contains("better xp") || lower.contains("xp per kill")))
        {
            Matcher variant = LEVEL_VARIANT.matcher(sentence);
            if (variant.find())
            {
                facts.xpPriorityVariant = "level " + variant.group(1);
            }
        }
    }

    private static boolean isPositiveProtectionPrayer(String sentence)
    {
        if (!sentence.contains("protect from"))
        {
            return false;
        }
        return !sentence.contains("does not") && !sentence.contains("doesn t") &&
            !sentence.contains("will not") && !sentence.contains("won t") &&
            !sentence.contains("cannot") && !sentence.contains("can t") &&
            !sentence.contains("not affected") && !sentence.contains("aren t affected") &&
            !sentence.contains("no effect");
    }

    private static boolean isCannonSentence(String sentence)
    {
        return sentence.contains("allows for a cannon") ||
            sentence.contains("cannon may be used") ||
            sentence.contains("multicannon can be used") ||
            sentence.contains("allows a cannon");
    }

    private static List<String> sentences(String text)
    {
        List<String> sentences = new ArrayList<>();
        for (String value : text.split("(?<=[.!?])\\s+|\\r?\\n"))
        {
            String sentence = value.replaceFirst("^EXCERPT:\\s*", "")
                .replaceFirst("^[-*]\\s*", "").trim();
            if (sentence.length() >= 12 && sentence.length() <= 350 &&
                !sentence.startsWith("SOURCE:") && !sentence.startsWith("URL:"))
            {
                sentences.add(sentence);
            }
        }
        return sentences;
    }

    private static void addSentenceIfMissing(List<String> sentences, String addition, int limit)
    {
        String normalizedAddition = normalize(addition);
        for (String sentence : sentences)
        {
            if (normalize(sentence).equals(normalizedAddition))
            {
                return;
            }
        }
        if (sentences.size() < limit)
        {
            sentences.add(addition);
        }
    }

    private static void addAnchorIfPresent(List<String> anchors, String text, String anchor)
    {
        if (text.contains(anchor))
        {
            addValueIfMissing(anchors, anchor);
        }
    }

    private static void addValueIfMissing(List<String> values, String addition)
    {
        String normalizedAddition = normalize(addition);
        for (String value : values)
        {
            if (normalizedAddition.contains(normalize(value)))
            {
                return;
            }
        }
        values.add(addition);
    }

    private static void addOffensiveAnchors(List<String> anchors, String sentence)
    {
        for (String candidate : new String[]{
            "stab", "heavy ranged", "crush", "slash", "magic", "dragon hunter"})
        {
            addAnchorIfPresent(anchors, sentence, candidate);
        }
    }

    private static boolean containsNormalizedPhrase(String value, String phrase)
    {
        return !phrase.isEmpty() && (" " + value + " ").contains(" " + phrase + " ");
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
