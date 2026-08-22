package com.gielinorguide;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;

public final class MapMarkerController
{
    private final Client client;
    private final ClientThread clientThread;
    private final WorldMapPointManager pointManager;
    private final EventBus eventBus;
    private final BufferedImage markerImage = GuideIcons.mapMarker();
    private WorldMapPoint activeMarker;
    private boolean shortestPathRouteActive;

    public MapMarkerController(Client client, ClientThread clientThread,
        WorldMapPointManager pointManager, EventBus eventBus)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.pointManager = pointManager;
        this.eventBus = eventBus;
    }

    public void show(VerifiedLocation location)
    {
        removeGuideMarker();
        activeMarker = WorldMapPoint.builder()
            .worldPoint(location.getWorldPoint())
            .target(location.getWorldPoint())
            .image(markerImage)
            .tooltip(location.getName())
            .jumpOnClick(true)
            .name(location.getName())
            .build();
        pointManager.add(activeMarker);
        focusMap(location);
    }

    public void route(VerifiedLocation location)
    {
        route(location.getRouteWorldPoint());
    }

    public void routeFinalObjective(VerifiedLocation location)
    {
        route(location.getWorldPoint());
    }

    private void route(WorldPoint target)
    {
        removeGuideMarker();
        shortestPathRouteActive = true;
        clientThread.invokeLater(() ->
        {
            Player player = client.getLocalPlayer();
            WorldPoint start = player == null ? null :
                WorldPoint.fromLocalInstance(client, player.getLocalLocation());
            eventBus.post(new PluginMessage("shortestpath", "path",
                shortestPathPayload(target, start)));
            client.getWorldMap().setWorldMapPositionTarget(target);
        });
    }

    public void clear()
    {
        removeGuideMarker();
        if (shortestPathRouteActive)
        {
            shortestPathRouteActive = false;
            clientThread.invokeLater(() ->
                eventBus.post(new PluginMessage("shortestpath", "clear")));
        }
    }

    private void removeGuideMarker()
    {
        if (activeMarker != null)
        {
            pointManager.remove(activeMarker);
            activeMarker = null;
        }
    }

    private void focusMap(VerifiedLocation location)
    {
        clientThread.invokeLater(() ->
            client.getWorldMap().setWorldMapPositionTarget(location.getWorldPoint()));
    }

    static Map<String, Object> shortestPathPayload(WorldPoint target)
    {
        return shortestPathPayload(target, null);
    }

    static Map<String, Object> shortestPathPayload(WorldPoint target, WorldPoint start)
    {
        Map<String, Object> data = new HashMap<>();
        if (start != null)
        {
            data.put("start", start);
        }
        data.put("target", target);
        Map<String, Object> config = new HashMap<>();
        config.put("postTransports", true);
        data.put("config", config);
        return data;
    }
}
