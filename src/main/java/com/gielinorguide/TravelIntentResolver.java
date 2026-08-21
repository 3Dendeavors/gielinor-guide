package com.gielinorguide;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TravelIntentResolver
{
    private static final Pattern[] DESTINATION_PATTERNS = {
        Pattern.compile("(?i)\\b(?:get|go|travel|navigate|walk|run|teleport|tp)\\s+(?:me\\s+)?to\\s+(.+)$"),
        Pattern.compile("(?i)\\b(?:route|directions|path|way)\\s+to\\s+(.+)$"),
        Pattern.compile("(?i)\\b(?:fastest|quickest|shortest|best)\\s+(?:way|route|path)\\s+(?:to\\s+)?(.+)$"),
        Pattern.compile("(?i)^\\s*where(?:'s| is)\\s+(.+)$"),
        Pattern.compile("(?i)^\\s*(?:take|bring)\\s+me\\s+to\\s+(.+)$")
    };
    private static final Pattern TRAILING_CONTEXT = Pattern.compile(
        "(?i)\\s+(?:from\\s+(?:here|where i am|my location)|right now|please)\\s*$");

    public Optional<String> extractDestination(String question)
    {
        if (question == null)
        {
            return Optional.empty();
        }
        String compact = question.replace('\u2019', '\'').replaceAll("\\s+", " ").trim();
        for (Pattern pattern : DESTINATION_PATTERNS)
        {
            Matcher matcher = pattern.matcher(compact);
            if (matcher.find())
            {
                String destination = matcher.group(1).replaceAll("[?!.]+$", "").trim();
                destination = TRAILING_CONTEXT.matcher(destination).replaceFirst("").trim();
                destination = destination.replaceFirst("(?i)^the\\s+", "");
                if (!destination.isEmpty() && !isPronoun(destination) &&
                    !isActivityRatherThanPlace(destination))
                {
                    return Optional.of(destination);
                }
            }
        }
        return Optional.empty();
    }

    public boolean isTravelFollowUp(String question)
    {
        if (question == null)
        {
            return false;
        }
        String normalized = question.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
        return normalized.contains("get there") || normalized.contains("go there") ||
            normalized.contains("route there") || normalized.contains("directions there") ||
            normalized.contains("fastest way there") || normalized.contains("take me there") ||
            (normalized.contains("shortest path") &&
                normalized.matches(".*\\b(?:mark|route|navigate|use|set)\\b.*\\b(?:it|that|this)\\b.*")) ||
            normalized.matches("^(?:(?:what s|whats|what is|show me|give me) )?" +
                "(?:(?:the|teh) )?(?:route|directions|path)(?: from here)?$");
    }

    public boolean isDestinationSeeking(String question)
    {
        if (extractDestination(question).isPresent())
        {
            return true;
        }
        String normalized = question == null ? "" : question.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
        return normalized.startsWith("where ") ||
            normalized.matches(".*\\bhow (?:do|can|should) i (?:get to|reach|travel to)\\b.*") ||
            normalized.matches(".*\\b(?:what|which) (?:place|location|route)\\b.*");
    }

    public boolean shouldUseShortestPath(String question)
    {
        return isDestinationSeeking(question) ||
            WikiQueryPlanner.isAccessQuestion(question) ||
            WikiQueryPlanner.isAcquisitionQuestion(question) ||
            WikiQueryPlanner.isGoalAssistanceQuestion(question) ||
            WikiQueryPlanner.isGoalWalkthroughQuestion(question);
    }

    private static boolean isPronoun(String destination)
    {
        String normalized = destination.toLowerCase(Locale.ENGLISH);
        return normalized.equals("there") || normalized.equals("it") ||
            normalized.equals("that place");
    }

    private static boolean isActivityRatherThanPlace(String destination)
    {
        String normalized = destination.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
        return normalized.matches("^(?:level|lvl|train|raise|increase|improve)\\b.*") ||
            normalized.matches("^(?:make|earn)\\s+(?:money|gp)\\b.*") ||
            normalized.matches("^(?:kill|fight|beat|defeat)\\s+.+") ||
            normalized.matches("^(?:complete|finish|start|do)\\s+(?:a |an |the )?.+") ||
            normalized.contains(" at my level") || normalized.contains(" for my level") ||
            normalized.contains(" with my stats");
    }
}
