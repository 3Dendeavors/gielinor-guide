package com.gielinorguide;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.Skill;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BarracudaTrialsAdvisorTest
{
    private final BarracudaTrialsAdvisor advisor =
        new BarracudaTrialsAdvisor(new LocationResolver());

    @Test
    public void explainsAmbiguityAndReturnsThreeVerifiedChoices()
    {
        Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
        levels.put(Skill.SAILING, 60);
        GuideResponse response = advisor.answer(levels);

        assertTrue(response.getAnswer().contains("umbrella name"));
        assertTrue(response.getAnswer().contains("highest unlocked trial is The Jubbly Jive"));
        assertEquals(3, response.getDestinations().size());
        assertEquals("storm-tempor", response.getDestinations().get(0).getId());
        assertEquals("backwater", response.getDestinations().get(1).getId());
        assertEquals("porth-gwenith", response.getDestinations().get(2).getId());
    }

    @Test
    public void firstTrialRequiresThirtySailing()
    {
        GuideResponse response = advisor.answer(Collections.singletonMap(Skill.SAILING, 12));
        assertTrue(response.getAnswer().contains("first trial unlocks at level 30"));
    }
}
