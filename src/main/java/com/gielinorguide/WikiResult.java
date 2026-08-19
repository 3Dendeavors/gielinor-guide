package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WikiResult
{
    private final List<WikiSource> sources;
    private final List<VerifiedLocation> destinations;
    private final boolean available;

    public WikiResult(List<WikiSource> sources, boolean available)
    {
        this(sources, available, Collections.emptyList());
    }

    public WikiResult(List<WikiSource> sources, boolean available,
        List<VerifiedLocation> destinations)
    {
        this.sources = Collections.unmodifiableList(new ArrayList<>(sources));
        this.destinations = Collections.unmodifiableList(new ArrayList<>(destinations));
        this.available = available;
    }

    public static WikiResult unavailable()
    {
        return new WikiResult(Collections.emptyList(), false);
    }

    public List<WikiSource> getSources()
    {
        return sources;
    }

    public List<VerifiedLocation> getDestinations()
    {
        return destinations;
    }

    /** The canonical page returned by MediaWiki, after redirects are resolved. */
    public WikiSource getPrimarySource()
    {
        return sources.isEmpty() ? null : sources.get(0);
    }

    public boolean isAvailable()
    {
        return available;
    }

    public String asGroundingText()
    {
        if (!available)
        {
            return "The OSRS Wiki lookup failed. Do not state specific facts unless they are in the verified location catalog; clearly say when you cannot verify something.";
        }
        if (sources.isEmpty())
        {
            return "The OSRS Wiki search returned no useful pages. Do not guess; clearly state what could not be verified.";
        }

        StringBuilder result = new StringBuilder();
        for (WikiSource source : sources)
        {
            result.append("SOURCE: ").append(source.getTitle()).append('\n')
                .append("URL: ").append(source.getUrl()).append('\n')
                .append("EXCERPT: ").append(source.getExcerpt()).append("\n\n");
        }
        return result.toString();
    }
}
