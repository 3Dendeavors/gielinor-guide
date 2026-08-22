package com.gielinorguide;

import java.util.HashSet;
import java.util.Set;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerContextProviderTest
{
    @Test
    public void completedDiaryContextIncludesOnlyCompletedTiers()
    {
        Set<Integer> completed = new HashSet<>();
        completed.add(VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE);
        completed.add(VarbitID.KANDARIN_DIARY_MEDIUM_COMPLETE);

        String context = PlayerContextProvider.completedAchievementDiaryTiers(
            varbitId -> completed.contains(varbitId) ? 1 : 0);

        assertTrue(context.contains("Ardougne Medium"));
        assertTrue(context.contains("Kandarin Medium"));
        assertFalse(context.contains("Kandarin Hard"));
    }

    @Test
    public void completedDiaryContextExplicitlyReportsNone()
    {
        assertTrue(PlayerContextProvider.completedAchievementDiaryTiers(varbitId -> 0)
            .equals("none found"));
    }
}
