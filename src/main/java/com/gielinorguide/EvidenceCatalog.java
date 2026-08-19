package com.gielinorguide;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class EvidenceCatalog
{
    private final Map<String, String> evidence;

    private EvidenceCatalog(Map<String, String> evidence)
    {
        this.evidence = Collections.unmodifiableMap(new LinkedHashMap<>(evidence));
    }

    static EvidenceCatalog create(WikiResult wikiResult, String playerContext,
        List<VerifiedLocation> destinations, TravelResolver travelResolver)
    {
        Map<String, String> entries = new LinkedHashMap<>();
        int wikiIndex = 1;
        for (WikiSource source : wikiResult.getSources())
        {
            entries.put("W" + wikiIndex++, source.getTitle() + "\n" + source.getExcerpt());
        }
        int locationIndex = 1;
        int travelIndex = 1;
        for (VerifiedLocation destination : destinations)
        {
            entries.put("L" + locationIndex++, destination.getName() + "\n" +
                destination.getGuidance());
            for (VerifiedTravelOption option : travelResolver.forDestination(destination.getId()))
            {
                entries.put("T" + travelIndex++, option.getName() + "\n" +
                    option.getGuidance());
            }
        }
        if (playerContext != null && !playerContext.trim().isEmpty())
        {
            entries.put("P1", playerContext.trim());
        }
        return new EvidenceCatalog(entries);
    }

    boolean containsQuote(String id, String quote)
    {
        String source = evidence.get(id == null ? "" : id.toUpperCase(Locale.ENGLISH));
        String normalizedQuote = normalize(quote);
        return source != null && !normalizedQuote.isEmpty() &&
            normalize(source).contains(normalizedQuote);
    }

    String asPromptText()
    {
        if (evidence.isEmpty())
        {
            return "No evidence entries are available.";
        }
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : evidence.entrySet())
        {
            result.append('[').append(entry.getKey()).append("]\n")
                .append(entry.getValue()).append("\n\n");
        }
        return result.toString();
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'')
            .replaceAll("\\s+", " ").trim();
    }
}
