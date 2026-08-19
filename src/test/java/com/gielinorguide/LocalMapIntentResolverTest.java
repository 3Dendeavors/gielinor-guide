package com.gielinorguide;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocalMapIntentResolverTest
{
    private final LocalMapIntentResolver resolver =
        new LocalMapIntentResolver(new LocationResolver());

    @Test
    public void resolvesCommonMapSlangOnlyForVerifiedDestinations()
    {
        assertEquals("grand-exchange", resolver.resolve("Pin GE on the map").get().getId());
        assertEquals("falador-hairdresser", resolver.resolve("Waypoint the hairdresser").get().getId());
        assertEquals("king-narnode-shareen", resolver.resolve("Mark King Narnode on map").get().getId());
        assertTrue(resolver.resolve("Ping the Grand Exchange").isPresent());
    }

    @Test
    public void rejectsUnverifiedAndNonMapRequests()
    {
        assertFalse(resolver.resolve("Mark Imaginary Castle on the map").isPresent());
        assertFalse(resolver.resolve("What is sold at the GE?").isPresent());
    }
}
