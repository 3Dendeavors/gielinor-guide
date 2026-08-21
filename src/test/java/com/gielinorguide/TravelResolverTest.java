package com.gielinorguide;

import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TravelResolverTest
{
    private final LocationResolver locationResolver = new LocationResolver();
    private final TravelResolver travelResolver = new TravelResolver();

    @Test
    public void hairdresserHasVerifiedTeleportAndRingAlternatives()
    {
        List<VerifiedTravelOption> options = travelResolver.forDestination("falador-hairdresser");
        assertEquals("Falador Teleport", options.get(0).getName());
        assertEquals("Ring of wealth to Falador Park", options.get(1).getName());
        assertTrue(options.get(0).getGuidance().contains("37 Magic"));
    }

    @Test
    public void unresolvedDestinationsNeverReceiveInventedTravelAdvice()
    {
        assertTrue(travelResolver.asGroundingText(Collections.emptyList())
            .contains("Do not invent"));
        assertTrue(travelResolver.forDestination("imaginary-castle").isEmpty());
    }

    @Test
    public void grandExchangeRoutesPreferChargedRing()
    {
        List<VerifiedTravelOption> options = travelResolver.forDestination("grand-exchange");
        assertEquals("Charged ring of wealth", options.get(0).getName());
        assertTrue(options.get(0).getGuidance().contains("uncharged ring cannot teleport"));
    }

    @Test
    public void sharedCatalogIncludesReviewedObservatoryAndCorpTeleports()
    {
        assertEquals("Ring of dueling to Castle Wars",
            travelResolver.forDestination("observatory").get(0).getName());
        assertEquals("Games necklace",
            travelResolver.forDestination("corporeal-beast").get(0).getName());
    }

    @Test
    public void slayerRoutesDoNotConfuseRingOfDuelingWithSlayerRing()
    {
        List<VerifiedTravelOption> tower = travelResolver.forDestination("slayer-tower");
        assertEquals("Slayer ring to Slayer Tower", tower.get(0).getName());
        assertTrue(tower.get(0).getGuidance().contains("ring of dueling"));
        assertEquals("Fairy ring CKS", tower.get(1).getName());

        List<VerifiedTravelOption> stronghold =
            travelResolver.forDestination("stronghold-slayer-cave");
        assertTrue(stronghold.get(0).getGuidance().contains("ring of dueling"));
        assertEquals("Spirit tree to Tree Gnome Stronghold",
            stronghold.get(1).getName());
    }

    @Test
    public void followUpWikiSearchIncludesResolvedDestination()
    {
        VerifiedLocation hairdresser = locationResolver.byId("falador-hairdresser");
        assertTrue(GuideService.buildWikiSearchQuery(
            "How do I get there from Varrock?", Collections.singletonList(hairdresser))
            .contains("Falador Hairdresser"));
    }

}
