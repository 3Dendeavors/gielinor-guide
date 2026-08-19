package com.gielinorguide;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WikiComparisonExpanderTest
{
    @Test
    public void petComparisonHasReviewableEvidenceCandidates()
    {
        List<String> candidates = WikiComparisonExpander.candidatePages("Pet");
        assertEquals(2, candidates.size());
        assertTrue(candidates.contains("Kitten"));
        assertTrue(candidates.contains("Gertrude's Cat"));
    }

    @Test
    public void unknownCategoriesDoNotInventCandidates()
    {
        assertTrue(WikiComparisonExpander.candidatePages("Something unknown").isEmpty());
    }

    @Test
    public void slayerPlanningUsesComplementaryComparisonEvidence()
    {
        List<String> masterCandidates =
            WikiComparisonExpander.candidatePages("Slayer Master");
        assertTrue(masterCandidates.contains("Slayer reward point"));
        assertTrue(masterCandidates.contains("Slayer training"));
        assertTrue(masterCandidates.contains("Mortimer"));

        List<String> pointCandidates =
            WikiComparisonExpander.candidatePages("Slayer reward point");
        assertTrue(pointCandidates.contains("Slayer Master"));
        assertTrue(pointCandidates.contains("Slayer training"));
        assertTrue(pointCandidates.contains("Mortimer"));

        List<String> trainingCandidates =
            WikiComparisonExpander.candidatePages("Slayer training");
        assertTrue(trainingCandidates.contains("Mortimer"));

        List<String> helmetCandidates =
            WikiComparisonExpander.candidatePages("Slayer helmet");
        assertTrue(helmetCandidates.contains("Slayer reward point"));

        List<String> mortimerCandidates =
            WikiComparisonExpander.candidatePages("Mortimer");
        assertTrue(mortimerCandidates.contains("Slayer Master"));
        assertTrue(mortimerCandidates.contains("Slayer training"));
    }
}
