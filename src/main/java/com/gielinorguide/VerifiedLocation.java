package com.gielinorguide;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import net.runelite.api.coords.WorldPoint;

public final class VerifiedLocation
{
    private final String id;
    private final String name;
    private final List<String> aliases;
    private final WorldPoint worldPoint;
    private final String guidance;
    private final String sourceUrl;

    public VerifiedLocation(String id, String name, List<String> aliases, WorldPoint worldPoint,
        String guidance, String sourceUrl)
    {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.aliases = Collections.unmodifiableList(aliases);
        this.worldPoint = Objects.requireNonNull(worldPoint);
        this.guidance = Objects.requireNonNull(guidance);
        this.sourceUrl = Objects.requireNonNull(sourceUrl);
    }

    public String getId()
    {
        return id;
    }

    public String getName()
    {
        return name;
    }

    public List<String> getAliases()
    {
        return aliases;
    }

    public WorldPoint getWorldPoint()
    {
        return worldPoint;
    }

    public String getGuidance()
    {
        return guidance;
    }

    public String getSourceUrl()
    {
        return sourceUrl;
    }
}
