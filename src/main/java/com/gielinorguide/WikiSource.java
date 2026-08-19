package com.gielinorguide;

import java.util.Objects;

public final class WikiSource
{
    private final String title;
    private final String url;
    private final String excerpt;

    public WikiSource(String title, String url, String excerpt)
    {
        this.title = Objects.requireNonNull(title);
        this.url = Objects.requireNonNull(url);
        this.excerpt = Objects.requireNonNull(excerpt);
    }

    public String getTitle()
    {
        return title;
    }

    public String getUrl()
    {
        return url;
    }

    public String getExcerpt()
    {
        return excerpt;
    }
}
