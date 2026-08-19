package com.gielinorguide;

import java.util.Locale;

final class GroundedResponsePolicy
{
    private GroundedResponsePolicy()
    {
    }

    static boolean shouldEnforce(String question, String wikiQueryOverride)
    {
        String normalized = normalize(question);
        if (normalized.isEmpty() || (wikiQueryOverride != null &&
            wikiQueryOverride.toLowerCase(Locale.ENGLISH).startsWith("slayer task/")))
        {
            return false;
        }

        // These new Slayer planning paths have no legacy response contract to
        // preserve, so require claim-level evidence from their first release.
        if (normalized.matches(".*\\bslayer (?:master|masters|point|points)\\b.*"))
        {
            return true;
        }
        if (WikiQueryPlanner.isChargingQuestion(question))
        {
            return true;
        }

        // These established flows have purpose-built expansion, comparison, or
        // deterministic handling. Keep them stable while evidence enforcement
        // is introduced for the error-prone procedural-mechanics class.
        if (WikiQueryPlanner.isAcquisitionQuestion(question) ||
            WikiQueryPlanner.isPurposeQuestion(question) ||
            WikiQueryPlanner.isComparisonQuestion(question) ||
            WikiQueryPlanner.isQuestRequirementQuestion(question) ||
            normalized.matches(".*\\b(?:train|training|xp|level|lvl)\\b.*") ||
            normalized.matches(".*\\b(?:route|travel|get to|go to|reach)\\b.*"))
        {
            return false;
        }

        return normalized.matches(".*\\b(?:order|sequence|which first|what first|first then|" +
                "before or after|same tick|tick eat|combo eat|prayer flick|woox walk|red x|" +
                "flinch|animation stall)\\b.*") ||
            normalized.matches(".*\\bhow (?:do|can) i\\b.*\\b(?:flick|combo|stall|flinch)\\b.*");
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
