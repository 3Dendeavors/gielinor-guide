package com.gielinorguide;

import java.util.List;
import java.util.Locale;

final class SlayerTaskIntentResolver
{
    boolean supports(String question, List<GuideMessage> history)
    {
        String normalized = normalize(question);
        if (normalized.matches(".*\\bslayer (?:task|assignment)\\b.*") ||
            normalized.matches(".*\\b(?:my|this|current|new|latest)(?: (?:new|latest|current))? " +
                "(?:task|assignment)\\b.*") ||
            normalized.matches(".*\\b(?:task|assignment) i (?:just )?(?:got|received|was assigned)\\b.*") ||
            normalized.matches(".*\\bfinish (?:my |this )?(?:task|assignment)\\b.*"))
        {
            return true;
        }
        if (!normalized.matches(".*\\b(?:it|them|those|monsters)\\b.*"))
        {
            if (!isCombatDetailQuestion(normalized) &&
                !WikiQueryPlanner.isReferentialFollowUp(question))
            {
                return false;
            }
        }
        int first = Math.max(0, history.size() - 4);
        for (int i = first; i < history.size(); i++)
        {
            String prior = normalize(history.get(i).getText());
            if (prior.contains("slayer task") || prior.contains("slayer assignment"))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isCombatDetailQuestion(String normalized)
    {
        return normalized.matches(".*\\bweak(?:ness|nesses)?\\b.*") ||
            normalized.matches(".*\\bweak to\\b.*") ||
            normalized.matches(".*\\b(?:defence|defense) (?:stat|stats|bonus|bonuses)\\b.*") ||
            normalized.matches(".*\\b(?:best|which|what) (?:attack )?style\\b.*");
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
