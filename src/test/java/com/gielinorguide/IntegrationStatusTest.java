package com.gielinorguide;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IntegrationStatusTest
{
    @Test
    public void reportsShortestPathStates()
    {
        assertEquals(IntegrationStatus.ShortestPath.NOT_INSTALLED,
            IntegrationStatus.evaluate(false, false, false, "", false).getShortestPath());
        assertEquals(IntegrationStatus.ShortestPath.DISABLED,
            IntegrationStatus.evaluate(true, false, false, "", false).getShortestPath());
        assertTrue(IntegrationStatus.evaluate(true, true, false, "", false)
            .isShortestPathReady());
    }

    @Test
    public void reportsOpenAiSetupWithoutRetainingOrExposingTheKey()
    {
        assertEquals(IntegrationStatus.OpenAi.EXTERNAL_REQUESTS_OFF,
            IntegrationStatus.evaluate(true, true, false, "secret", false).getOpenAi());
        assertEquals(IntegrationStatus.OpenAi.KEY_MISSING,
            IntegrationStatus.evaluate(true, true, true, "  ", false).getOpenAi());
        assertEquals(IntegrationStatus.OpenAi.READY,
            IntegrationStatus.evaluate(true, true, true, "configured", false).getOpenAi());
    }

    @Test
    public void reportsPlayerContextOptIn()
    {
        assertFalse(IntegrationStatus.evaluate(true, true, false, "", false)
            .isPlayerContextEnabled());
        assertTrue(IntegrationStatus.evaluate(true, true, false, "", true)
            .isPlayerContextEnabled());
    }
}
