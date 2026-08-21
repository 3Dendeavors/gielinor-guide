package com.gielinorguide;

import com.google.gson.Gson;
import java.util.Arrays;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WikiAcquisitionExpanderTest
{
    @Test
    public void extractsRecipeAndComponentPagesFromCreationSection()
    {
        String wikiText = "==Creation==\n{{Recipe\n" +
            "|skill1 = Magic\n|skill1lvl = 75\n|skill1boostable = No\n" +
            "|mat1 = Leviathan's lure\n|mat1cost = No\n" +
            "|mat2 = Siren's staff\n|mat3 = Executioner's axe head\n" +
            "|mat4 = Eye of the duke\n|mat5 = Blood rune\n" +
            "|mat5quantity = 2000\n|output1 = Soulreaper axe\n}}\n" +
            "==Products==\nLater text";
        WikiAcquisitionExpander expander = new WikiAcquisitionExpander(
            new OkHttpClient(), new Gson());

        WikiAcquisitionExpander.RecipeGrounding recipe = expander.parseCreation(
            "Soulreaper axe", "https://oldschool.runescape.wiki/w/Soulreaper_axe", wikiText);

        assertEquals(Arrays.asList("Leviathan's lure", "Siren's staff",
            "Executioner's axe head", "Eye of the duke", "Blood rune"),
            recipe.getComponents());
        assertTrue(recipe.getSource().getExcerpt().contains("75 Magic (not boostable)"));
        assertTrue(recipe.getSource().getExcerpt().contains("2000 x Blood rune"));
        assertEquals("https://oldschool.runescape.wiki/w/Soulreaper_axe#Creation",
            recipe.getSource().getUrl());
    }

    @Test
    public void recognizesAcquisitionWithoutTreatingTravelAsItemAcquisition()
    {
        assertTrue(WikiQueryPlanner.isAcquisitionQuestion("how do i get soul reaper axe?"));
        assertTrue(WikiQueryPlanner.isAcquisitionQuestion("what drops the whip"));
        org.junit.Assert.assertFalse(WikiQueryPlanner.isAcquisitionQuestion(
            "how do i get to the Grand Exchange"));
    }

    @Test
    public void extractsMultiPieceGoalFromRenderedRecipeTable()
    {
        String html = "<p>Crystal armour seeds come from the Gauntlet.</p>" +
            "<table><tr><td><a title=\"Crystal body\">Crystal body</a> (Creation)</td>" +
            "<td>74 Crafting 74 Smithing</td><td>3 × " +
            "<a title=\"Crystal armour seed\">Crystal armour seed</a> 150 × " +
            "<a title=\"Crystal shard\">Crystal shard</a></td></tr>" +
            "<tr><td><a title=\"Crystal helm\">Crystal helm</a> (Creation)</td>" +
            "<td>1 × Crystal armour seed 50 × Crystal shard</td></tr>" +
            "<tr><td><a title=\"Crystal legs\">Crystal legs</a> (Creation)</td>" +
            "<td>2 × Crystal armour seed 100 × Crystal shard</td></tr></table>" +
            "<h2>Item sources</h2>Reward Chest (The Gauntlet)";
        WikiAcquisitionExpander expander = new WikiAcquisitionExpander(
            new OkHttpClient(), new Gson());

        WikiAcquisitionExpander.RecipeGrounding goal = expander.parseRenderedGoal(
            "Crystal armour seed", "https://oldschool.runescape.wiki/w/Crystal_armour_seed", html);

        assertTrue(goal.getSource().getExcerpt().contains("3 × Crystal armour seed"));
        assertTrue(goal.getSource().getExcerpt().contains("Reward Chest (The Gauntlet)"));
        assertTrue(goal.getComponents().contains("Crystal body"));
        assertTrue(goal.getComponents().contains("Crystal shard"));
        assertTrue(goal.getComponents().contains("Crystal helm"));
        assertTrue(goal.getComponents().contains("Crystal legs"));
        assertEquals("https://oldschool.runescape.wiki/w/Crystal_armour_seed#Creation",
            goal.getSource().getUrl());
    }

    @Test
    public void itemSourceDetailsUseAnAnchorThatPreservesPrimaryPageEvidence()
    {
        String html = "<h2>Item sources</h2><table><tr><td>" +
            "<a title=\"Hill Giant\">Hill Giant</a></td><td>1/5,000</td></tr></table>";
        WikiAcquisitionExpander expander = new WikiAcquisitionExpander(
            new OkHttpClient(), new Gson());

        WikiAcquisitionExpander.RecipeGrounding goal = expander.parseRenderedGoal(
            "Giant champion scroll",
            "https://oldschool.runescape.wiki/w/Giant_champion_scroll", html);

        assertEquals("https://oldschool.runescape.wiki/w/Giant_champion_scroll#Item_sources",
            goal.getSource().getUrl());
        assertTrue(goal.getComponents().contains("Hill Giant"));
    }
}
