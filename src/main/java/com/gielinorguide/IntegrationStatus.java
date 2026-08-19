package com.gielinorguide;

public final class IntegrationStatus
{
    public enum ShortestPath
    {
        READY,
        DISABLED,
        NOT_INSTALLED
    }

    public enum OpenAi
    {
        READY,
        EXTERNAL_REQUESTS_OFF,
        KEY_MISSING
    }

    private final ShortestPath shortestPath;
    private final OpenAi openAi;
    private final boolean playerContextEnabled;

    private IntegrationStatus(ShortestPath shortestPath, OpenAi openAi,
        boolean playerContextEnabled)
    {
        this.shortestPath = shortestPath;
        this.openAi = openAi;
        this.playerContextEnabled = playerContextEnabled;
    }

    public static IntegrationStatus evaluate(boolean shortestPathInstalled,
        boolean shortestPathActive, boolean externalRequestsEnabled, String apiKey,
        boolean playerContextEnabled)
    {
        ShortestPath shortestPath = !shortestPathInstalled
            ? ShortestPath.NOT_INSTALLED
            : shortestPathActive ? ShortestPath.READY : ShortestPath.DISABLED;
        OpenAi openAi = !externalRequestsEnabled
            ? OpenAi.EXTERNAL_REQUESTS_OFF
            : apiKey == null || apiKey.trim().isEmpty() ? OpenAi.KEY_MISSING : OpenAi.READY;
        return new IntegrationStatus(shortestPath, openAi, playerContextEnabled);
    }

    public ShortestPath getShortestPath()
    {
        return shortestPath;
    }

    public OpenAi getOpenAi()
    {
        return openAi;
    }

    public boolean isPlayerContextEnabled()
    {
        return playerContextEnabled;
    }

    public boolean isShortestPathReady()
    {
        return shortestPath == ShortestPath.READY;
    }
}
