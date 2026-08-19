package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GuideResponse
{
    public enum Routing
    {
        NONE,
        ROUTE_NOW,
        AFTER_PREPARATION
    }

    private final String answer;
    private final List<WikiSource> sources;
    private final List<VerifiedLocation> destinations;
    private final Routing routing;

    public GuideResponse(String answer, List<WikiSource> sources, List<VerifiedLocation> destinations)
    {
        this(answer, sources, destinations, Routing.NONE);
    }

    public GuideResponse(String answer, List<WikiSource> sources,
        List<VerifiedLocation> destinations, Routing routing)
    {
        this.answer = answer;
        this.sources = Collections.unmodifiableList(new ArrayList<>(sources));
        this.destinations = Collections.unmodifiableList(new ArrayList<>(destinations));
        this.routing = routing;
    }

    public String getAnswer()
    {
        return answer;
    }

    public List<WikiSource> getSources()
    {
        return sources;
    }

    public List<VerifiedLocation> getDestinations()
    {
        return destinations;
    }

    public Routing getRouting()
    {
        return routing;
    }
}
