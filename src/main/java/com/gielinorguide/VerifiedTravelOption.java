package com.gielinorguide;

import java.util.Objects;

public final class VerifiedTravelOption
{
    private final String destinationId;
    private final String name;
    private final String guidance;
    private final String sourceUrl;

    public VerifiedTravelOption(String destinationId, String name, String guidance, String sourceUrl)
    {
        this.destinationId = Objects.requireNonNull(destinationId);
        this.name = Objects.requireNonNull(name);
        this.guidance = Objects.requireNonNull(guidance);
        this.sourceUrl = Objects.requireNonNull(sourceUrl);
    }

    public String getDestinationId()
    {
        return destinationId;
    }

    public String getName()
    {
        return name;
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
