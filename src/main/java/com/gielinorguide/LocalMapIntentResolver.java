package com.gielinorguide;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class LocalMapIntentResolver
{
    private final LocationResolver locationResolver;

    public LocalMapIntentResolver(LocationResolver locationResolver)
    {
        this.locationResolver = locationResolver;
    }

    public Optional<VerifiedLocation> resolve(String question)
    {
        String normalized = question.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
        boolean mapCommand = normalized.contains("show on map") ||
            normalized.contains("show me on map") || normalized.contains("mark the map") ||
            normalized.contains("mark on map") || normalized.contains("map marker") ||
            normalized.contains("add marker") || normalized.contains("place marker") ||
            normalized.contains("drop a pin") || normalized.contains("pin on map") ||
            normalized.startsWith("pin ") || normalized.startsWith("mark ") ||
            normalized.startsWith("map ") || normalized.startsWith("waypoint ") ||
            normalized.startsWith("ping ");
        if (!mapCommand)
        {
            return Optional.empty();
        }

        List<VerifiedLocation> destinations = locationResolver.resolveMentions(question);
        return destinations.size() == 1 ? Optional.of(destinations.get(0)) : Optional.empty();
    }
}
