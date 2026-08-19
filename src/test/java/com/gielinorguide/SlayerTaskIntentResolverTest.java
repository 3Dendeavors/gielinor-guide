package com.gielinorguide;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SlayerTaskIntentResolverTest
{
    private final SlayerTaskIntentResolver resolver = new SlayerTaskIntentResolver();

    @Test
    public void recognizesNaturalTaskHelpQuestions()
    {
        assertTrue(resolver.supports("help me finish my slayer task", Collections.emptyList()));
        assertTrue(resolver.supports("whats the safest way to do this slayer assignment", Collections.emptyList()));
        assertTrue(resolver.supports("where are the monsters for my current task", Collections.emptyList()));
        assertFalse(resolver.supports("what is the fastest way to train slayer", Collections.emptyList()));
    }

    @Test
    public void keepsSlayerContextForShortFollowUps()
    {
        java.util.List<GuideMessage> history = Arrays.asList(
            new GuideMessage(GuideMessage.Role.USER, "help with my slayer task"),
            new GuideMessage(GuideMessage.Role.ASSISTANT, "Your Slayer assignment is aberrant spectres."));
        assertTrue(resolver.supports("where do i fight them safely", history));
    }
}
