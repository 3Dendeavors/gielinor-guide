package com.gielinorguide;

import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MapMarkerControllerTest
{
    @Test
    public void buildsSupportedShortestPathTargetPayload()
    {
        WorldPoint target = new WorldPoint(3165, 3490, 0);
        Map<String, Object> payload = MapMarkerController.shortestPathPayload(target);

        assertEquals(2, payload.size());
        assertEquals(target, payload.get("target"));
        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) payload.get("config");
        assertEquals(true, config.get("postTransports"));
    }

    @Test
    public void includesCanonicalStartForInstancedAreas()
    {
        WorldPoint start = new WorldPoint(1882, 5095, 0);
        WorldPoint target = new WorldPoint(2541, 3029, 0);
        Map<String, Object> payload = MapMarkerController.shortestPathPayload(target, start);

        assertEquals(3, payload.size());
        assertEquals(start, payload.get("start"));
        assertEquals(target, payload.get("target"));
    }
}
