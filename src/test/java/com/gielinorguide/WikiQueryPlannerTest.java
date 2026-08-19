package com.gielinorguide;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WikiQueryPlannerTest
{
    @Test
    public void targetsSkillTrainingGuidesInsteadOfRawQuestions()
    {
        assertEquals("Sailing training", WikiQueryPlanner.plan("best way to level sailing?"));
        assertEquals("Magic training", WikiQueryPlanner.plan("what is the fastest way to train magic"));
        assertEquals("Ranged training", WikiQueryPlanner.plan("best ranged xp at my level"));
    }

    @Test
    public void stripsAcquisitionQuestionScaffolding()
    {
        assertEquals("Soulreaper axe", WikiQueryPlanner.plan("how to get soul reaper axe?"));
        assertEquals("Hellcat", WikiQueryPlanner.plan("how can I obtain a hellcat in OSRS?"));
    }

    @Test
    public void leavesOtherQuestionsIntact()
    {
        assertEquals("What does Protect from Magic do?",
            WikiQueryPlanner.plan("What does Protect from Magic do?"));
    }

    @Test
    public void doesNotDuplicateCanonicalDestinationInSearchQuery()
    {
        VerifiedLocation lumbridge = new LocationResolver().byId("lumbridge");
        assertEquals("Lumbridge", GuideService.buildWikiSearchQuery(
            "how od i get to lumby", Collections.singletonList(lumbridge)));
    }

    @Test
    public void recognizesOpenEndedComparisonsWithoutHijackingTrainingOrTravel()
    {
        assertTrue(WikiQueryPlanner.isComparisonQuestion(
            "whats teh easiest cosmetic pet to obtain?"));
        assertTrue(WikiQueryPlanner.isComparisonQuestion("what is the lowest effort pet"));
        assertFalse(WikiQueryPlanner.isComparisonQuestion("best way to level sailing"));
        assertFalse(WikiQueryPlanner.isComparisonQuestion("fastest route to Falador"));
    }

    @Test
    public void recognizesQuestRequirementQuestions()
    {
        assertEquals("At First Light",
            WikiQueryPlanner.plan("what do i need for at first light quest"));
        assertTrue(WikiQueryPlanner.isQuestRequirementQuestion(
            "what do i need for at first light quest"));
    }
}
