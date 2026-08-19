package com.gielinorguide;

import net.runelite.api.coords.WorldPoint;

/** Reapplies an interior objective after the player crosses into its map space. */
final class FinalObjectiveRouteTracker
{
    private static final int DIFFERENT_MAP_DISTANCE = 512;
    private static final int SAME_AREA_DISTANCE = 128;
    private VerifiedLocation destination;
    private boolean approachedFromDifferentMap;

    synchronized void arm(VerifiedLocation candidate)
    {
        if (candidate != null && candidate.getGuidance().contains("final objective"))
        {
            destination = candidate;
            approachedFromDifferentMap = false;
        }
        else
        {
            clear();
        }
    }

    synchronized VerifiedLocation update(WorldPoint player)
    {
        if (destination == null || player == null)
        {
            return null;
        }
        int distance = player.distanceTo(destination.getWorldPoint());
        if (distance > DIFFERENT_MAP_DISTANCE)
        {
            approachedFromDifferentMap = true;
            return null;
        }
        if (!approachedFromDifferentMap || distance > SAME_AREA_DISTANCE)
        {
            return null;
        }
        VerifiedLocation result = destination;
        clear();
        return result;
    }

    synchronized void clear()
    {
        destination = null;
        approachedFromDifferentMap = false;
    }
}
