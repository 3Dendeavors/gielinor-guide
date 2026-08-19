package com.gielinorguide;

import java.util.List;
import java.util.Locale;

final class SlayerTaskIntentResolver
{
    boolean supports(String question, List<GuideMessage> history)
    {
        String normalized = normalize(question);
        if (normalized.matches(".*\\bslayer (?:task|assignment)\\b.*") ||
            normalized.matches(".*\\b(?:my|this|current) task\\b.*") ||
            normalized.matches(".*\\bfinish (?:my |this )?task\\b.*"))
        {
            return true;
        }
        if (!normalized.matches(".*\\b(?:it|them|those|monsters)\\b.*"))
        {
            return false;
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

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }
}
