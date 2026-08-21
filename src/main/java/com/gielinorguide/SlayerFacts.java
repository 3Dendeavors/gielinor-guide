package com.gielinorguide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parsed player and Wiki evidence used by the Slayer answer policy. */
final class SlayerFacts
{
    final List<VerifiedLocation> destinations;
    final List<String> requiredItems = new ArrayList<>();
    final List<String> accessSentences = new ArrayList<>();
    final List<String> accessAnchors = new ArrayList<>();
    final List<String> offensiveAnchors = new ArrayList<>();
    String task = "";
    String remaining = "";
    String assignedArea = "";
    String equipment = "";
    String attackStyle = "";
    String attributes = "";
    String weakness = "";
    String weaknessBonus = "";
    String defenceLevel = "";
    String magicLevel = "";
    String stabDefence = "";
    String slashDefence = "";
    String crushDefence = "";
    String magicDefence = "";
    String lightRangedDefence = "";
    String standardRangedDefence = "";
    String heavyRangedDefence = "";
    String requiredSentence = "";
    String protectionPrayerSentence = "";
    String protectionPrayer = "";
    boolean hasZeroDamageMetalDragonPlan;
    String xpPriorityVariant = "";
    String cannonSentence = "";
    String cannonballCount = "";
    String usefulSupplySentence = "";
    String routeInstruction = "";
    String locationSentence = "";
    String riskSentence = "";
    String combatAdviceSentence = "";
    String targetRecommendationSentence = "";
    String recommendedTarget = "";
    String travelSentence = "";
    String travelAnchor = "";
    String offensiveStyleSentence = "";
    String beneficialGearSentence = "";

    SlayerFacts(List<VerifiedLocation> destinations)
    {
        this.destinations = destinations;
    }

    boolean hasDefensiveStats()
    {
        return !defenceLevel.isEmpty() || !magicLevel.isEmpty() ||
            !stabDefence.isEmpty() || !slashDefence.isEmpty() ||
            !crushDefence.isEmpty() || !magicDefence.isEmpty() ||
            !lightRangedDefence.isEmpty() || !standardRangedDefence.isEmpty() ||
            !heavyRangedDefence.isEmpty();
    }

    boolean hasEqualStyleDefences()
    {
        if (stabDefence.isEmpty() || slashDefence.isEmpty() ||
            crushDefence.isEmpty() || magicDefence.isEmpty() ||
            lightRangedDefence.isEmpty() || standardRangedDefence.isEmpty() ||
            heavyRangedDefence.isEmpty())
        {
            return false;
        }
        String expected = normalize(stabDefence);
        return expected.equals(normalize(slashDefence)) &&
            expected.equals(normalize(crushDefence)) &&
            expected.equals(normalize(magicDefence)) &&
            expected.equals(normalize(lightRangedDefence)) &&
            expected.equals(normalize(standardRangedDefence)) &&
            expected.equals(normalize(heavyRangedDefence));
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
