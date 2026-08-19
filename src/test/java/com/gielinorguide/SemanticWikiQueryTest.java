package com.gielinorguide;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SemanticWikiQueryTest
{
    @Test
    public void parsesQueryAndIntent()
    {
        SemanticWikiQuery plan = SemanticWikiQuery.parse(new Gson(),
            "{\"query\":\"Emberlight\",\"intent\":\"acquisition\"}");

        assertEquals("Emberlight", plan.getQuery());
        assertEquals(SemanticWikiQuery.Intent.ACQUISITION, plan.getIntent());
    }

    @Test
    public void parsesDiaryPlan()
    {
        SemanticWikiQuery plan = SemanticWikiQuery.parse(new Gson(),
            "{\"query\":\"Varrock Diary#Hard\",\"intent\":\"diary\"}");

        assertEquals("Varrock Diary#Hard", plan.getQuery());
        assertEquals(SemanticWikiQuery.Intent.DIARY, plan.getIntent());
    }
}
