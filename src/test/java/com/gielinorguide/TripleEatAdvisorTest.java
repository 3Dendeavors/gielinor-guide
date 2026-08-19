package com.gielinorguide;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TripleEatAdvisorTest
{
    private final TripleEatAdvisor advisor = new TripleEatAdvisor();

    @Test
    public void usesNormalFoodThenPotionThenKarambwan()
    {
        String answer = advisor.answer(
            "- Inventory: Saradomin brew(4), manta ray x3, cooked karambwan x3");

        assertTrue(advisor.supports("how to triple eat"));
        assertTrue(answer.contains(
            "manta ray → saradomin brew → cooked karambwan"));
        assertTrue(answer.contains("potion goes in the middle"));
        assertTrue(answer.indexOf("manta ray") < answer.indexOf("saradomin brew"));
        assertTrue(answer.indexOf("saradomin brew") < answer.indexOf("cooked karambwan"));
    }

    @Test
    public void questionRoutesToDedicatedComboEatingPage()
    {
        assertEquals("Food/Fast foods", WikiQueryPlanner.plan("how to triple eat"));
        assertEquals("https://oldschool.runescape.wiki/w/Food/Fast_foods#Combo_eating",
            WikiPageCatalog.addPreferredSectionAnchor("Food/Fast foods",
                "https://oldschool.runescape.wiki/w/Food/Fast_foods"));
    }
}
