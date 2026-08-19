package com.gielinorguide;

import java.awt.image.BufferedImage;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class GuideIconsTest
{
    @Test
    public void mapMarkerIsLargeEnoughToRemainVisible()
    {
        BufferedImage marker = GuideIcons.mapMarker();
        assertTrue(marker.getWidth() >= 32);
        assertTrue(marker.getHeight() >= 40);
    }
}
