package com.gielinorguide;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SlayerTaskSnapshotTest
{
    @Test
    public void buildsPrivateContextAndCanonicalWikiPage()
    {
        SlayerTaskSnapshot task = new SlayerTaskSnapshot(
            "Aberrant spectres", "Slayer Tower", 150, 83);

        assertTrue(task.isActive());
        assertTrue(task.getWikiPageTitle().equals("Slayer task/Aberrant spectres"));
        assertTrue(task.asPlayerContext().contains("Remaining: 83"));
        assertTrue(task.asPlayerContext().contains("Assigned area: Slayer Tower"));
    }

    @Test
    public void blankOrCompletedTaskIsInactive()
    {
        assertFalse(new SlayerTaskSnapshot("", "", 0, 0).isActive());
        assertFalse(new SlayerTaskSnapshot("Gargoyles", "", 120, 0).isActive());
    }
}
