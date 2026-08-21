package com.gielinorguide;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GuideDestinationSelectionTest
{
    private final LocationResolver locations = new LocationResolver();

    @Test
    public void shortestPathUsesTheVerifiedLocationNamedByTheAnswer()
    {
        VerifiedLocation tower = locations.byId("slayer-tower");
        VerifiedLocation stronghold = locations.byId("stronghold-slayer-cave");

        List<VerifiedLocation> selected = GuideService.selectResponseDestinations(
            "how do i get to bloodvelds for my slayer task",
            "Go to Slayer Tower and use the Route action.",
            Arrays.asList(stronghold, tower), Collections.singletonList(tower));

        assertEquals(1, selected.size());
        assertEquals("slayer-tower", selected.get(0).getId());
    }

    @Test
    public void multipleUnchosenLocationsNeverProduceAnArbitraryRoute()
    {
        List<VerifiedLocation> selected = GuideService.selectResponseDestinations(
            "where do i fight them", "There are several valid locations.",
            Arrays.asList(locations.byId("slayer-tower"),
                locations.byId("stronghold-slayer-cave")), Collections.emptyList());

        assertTrue(selected.isEmpty());
    }

    @Test
    public void aSingleVerifiedDestinationRemainsRouteable()
    {
        VerifiedLocation tower = locations.byId("slayer-tower");
        List<VerifiedLocation> selected = GuideService.selectResponseDestinations(
            "what is the route", "Use the Route action.",
            Collections.singletonList(tower), Collections.emptyList());

        assertEquals(Collections.singletonList(tower), selected);
    }
}
