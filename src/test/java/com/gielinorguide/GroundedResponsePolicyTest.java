package com.gielinorguide;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GroundedResponsePolicyTest
{
    @Test
    public void enforcesEvidenceForOrderSensitiveMechanics()
    {
        assertTrue(GroundedResponsePolicy.shouldEnforce("what order do I combo eat in?", null));
        assertTrue(GroundedResponsePolicy.shouldEnforce("how do I prayer flick?", null));
        assertTrue(GroundedResponsePolicy.shouldEnforce("can I eat these in the same tick?", null));
    }

    @Test
    public void preservesEstablishedAnswerPipelines()
    {
        assertFalse(GroundedResponsePolicy.shouldEnforce("help me do my slayer task",
            "Slayer task/Aberrant spectres"));
        assertFalse(GroundedResponsePolicy.shouldEnforce("how do I get a soulreaper axe?", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce("what is revenant ether for?", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce("what is the easiest pet?", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce("am I ready for MM2?", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce("fastest route to Falador", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce("how should I train Slayer?", null));
    }

    @Test
    public void newSlayerPlanningPathsRequireEvidenceWithoutChangingTaskHandling()
    {
        assertTrue(GroundedResponsePolicy.shouldEnforce(
            "which Slayer master should I use for Slayer points?", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce(
            "help me get my Slayer helmet", null));
        assertFalse(GroundedResponsePolicy.shouldEnforce(
            "help me do my Slayer task", "Slayer task/Aberrant spectres"));
    }

    @Test
    public void chargingAnswersRequireItemSpecificEvidence()
    {
        assertTrue(GroundedResponsePolicy.shouldEnforce(
            "how can I get more charges for my trident of the swamp?", null));
    }
}
