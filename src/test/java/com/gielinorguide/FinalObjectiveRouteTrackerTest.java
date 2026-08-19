package com.gielinorguide;

import java.util.Collections;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class FinalObjectiveRouteTrackerTest
{
    @Test
    public void reappliesFinalObjectiveOnceAfterEnteringInteriorMap()
    {
        VerifiedLocation objective = location(
            new WorldPoint(2443, 9785, 0), "Use this as the final objective");
        FinalObjectiveRouteTracker tracker = new FinalObjectiveRouteTracker();
        tracker.arm(objective);

        assertNull(tracker.update(new WorldPoint(2428, 3425, 0)));
        assertEquals(objective, tracker.update(new WorldPoint(2440, 9780, 0)));
        assertNull(tracker.update(new WorldPoint(2440, 9780, 0)));
    }

    @Test
    public void doesNotTrackOrdinaryEntranceTargets()
    {
        FinalObjectiveRouteTracker tracker = new FinalObjectiveRouteTracker();
        tracker.arm(location(new WorldPoint(2428, 3425, 0), "Verified entrance"));

        assertNull(tracker.update(new WorldPoint(3000, 3000, 0)));
        assertNull(tracker.update(new WorldPoint(2428, 3425, 0)));
    }

    private static VerifiedLocation location(WorldPoint point, String guidance)
    {
        return new VerifiedLocation("target", "Target", Collections.emptyList(), point,
            guidance, "https://oldschool.runescape.wiki/w/Target");
    }
}
