package com.gielinorguide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Skill;

public final class BarracudaTrialsAdvisor
{
    private final LocationResolver locationResolver;

    public BarracudaTrialsAdvisor(LocationResolver locationResolver)
    {
        this.locationResolver = locationResolver;
    }

    public boolean supports(String destination)
    {
        String normalized = destination.toLowerCase(Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
        return normalized.equals("barracuda trials") || normalized.equals("barracuda trial") ||
            normalized.equals("baracuda trials") || normalized.equals("baracuda trial");
    }

    public GuideResponse answer(Map<Skill, Integer> levels)
    {
        int sailing = levels.getOrDefault(Skill.SAILING, 0);
        String recommendation;
        if (sailing >= 72)
        {
            recommendation = "At " + sailing + " Sailing, your highest unlocked tier by level is The Gwenith Glide at Porth Gwenith; it also requires Regicide.";
        }
        else if (sailing >= 55)
        {
            recommendation = "At " + sailing + " Sailing, your highest unlocked trial is The Jubbly Jive at Backwater.";
        }
        else if (sailing >= 30)
        {
            recommendation = "At " + sailing + " Sailing, your unlocked trial is The Tempor Tantrum at The Storm Tempor.";
        }
        else
        {
            recommendation = "Your current Sailing level is " + sailing + "; the first trial unlocks at level 30.";
        }

        String answer = "Barracuda Trials is an umbrella name for three different destinations, so there is no single safe marker. " +
            recommendation + " The choices are: The Tempor Tantrum at The Storm Tempor (30), The Jubbly Jive at Backwater (55), " +
            "and The Gwenith Glide at Porth Gwenith (72 plus Regicide). Choose a named map button below or ask about that exact trial. " +
            "Shortest Path may only plan the land portion; these destinations are at sea.";

        List<VerifiedLocation> destinations = Arrays.asList(
            locationResolver.byId("storm-tempor"),
            locationResolver.byId("backwater"),
            locationResolver.byId("porth-gwenith"));
        List<WikiSource> sources = new ArrayList<>();
        sources.add(new WikiSource("Barracuda Trials - OSRS Wiki",
            "https://oldschool.runescape.wiki/w/Barracuda_Trials",
            "Verified trial levels, names, requirements, and locations."));
        return new GuideResponse(answer, sources, destinations);
    }
}
