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

        assertEquals(1, payload.size());
        assertEquals(target, payload.get("target"));
    }
}
