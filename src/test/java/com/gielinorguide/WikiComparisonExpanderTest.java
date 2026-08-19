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
}
