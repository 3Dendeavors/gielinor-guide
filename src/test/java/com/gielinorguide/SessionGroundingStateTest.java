package com.gielinorguide;

import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class SessionGroundingStateTest
{
    @Test
    public void reusesVerifiedEvidenceForReferentialFollowUp()
    {
        SessionGroundingState state = new SessionGroundingState();
        WikiResult recipe = new WikiResult(Collections.singletonList(new WikiSource(
            "Soulreaper axe - Creation",
            "https://oldschool.runescape.wiki/w/Soulreaper_axe#Creation",
            "Materials include four boss components.")), true);
        state.remember(recipe);

        assertSame(recipe, state.forFollowUp("okay, how do i get those pieces?"));
        assertSame(recipe, state.forFollowUp("where does each one come from?"));
        assertNull(state.forFollowUp("how do i get a dragon scimitar?"));
    }

    @Test
    public void clearDropsVerifiedFollowUpEvidence()
    {
        SessionGroundingState state = new SessionGroundingState();
        state.remember(new WikiResult(Collections.singletonList(new WikiSource(
            "Item", "https://example.invalid/item", "Verified.")), true));
        state.clear();
        assertNull(state.forFollowUp("how do i get those?"));
    }
}
