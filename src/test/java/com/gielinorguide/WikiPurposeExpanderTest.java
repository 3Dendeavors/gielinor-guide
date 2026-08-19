package com.gielinorguide;

import com.google.gson.Gson;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WikiPurposeExpanderTest
{
    @Test
    public void extractsEveryNamedUseFromUsesSection()
    {
        String wikiText = "==Uses==\n===Item charging===\n" +
            "* {{plink|Craw's bow}}\n* {{plink|Webweaver bow}}\n" +
            "* {{plink|Viggora's chainmace}}\n* {{plink|Bracelet of ethereum}}\n" +
            "==Creation==\nOther facts";
        WikiPurposeExpander expander = new WikiPurposeExpander(
            new OkHttpClient(), new Gson());

        WikiPurposeExpander.UsesGrounding uses = expander.parseUses(
            "Revenant ether", "https://oldschool.runescape.wiki/w/Revenant_ether", wikiText);

        assertEquals(4, uses.getLinkedPages().size());
        assertTrue(uses.getLinkedPages().contains("Bracelet of ethereum"));
        assertTrue(uses.getSource().getExcerpt().contains("Craw's bow"));
    }

    @Test
    public void recognizesPurposeQuestions()
    {
        assertTrue(WikiQueryPlanner.isPurposeQuestion("what are revenant ether for usually?"));
        assertTrue(WikiQueryPlanner.isPurposeQuestion("why should i keep these?"));
        assertTrue(WikiQueryPlanner.isPurposeQuestion("what can i do with this item"));
    }

    @Test
    public void extractsChargingMaterialsWithoutFetchingUnrelatedItemPages()
    {
        String wikiText = "==Charging==\nThe weapon holds up to 2,500 charges. " +
            "The following items are required for a single charge:\n" +
            "|1 x {{plink|Death rune}}\n|1 x {{plink|Chaos rune}}\n" +
            "|5 x {{plink|Fire rune}}\n|1 x {{plink|Zulrah's scales}}\n" +
            "Fully charging requires 2,500 death runes and 12,500 fire runes.\n" +
            "==Upgrading==\nOther facts";
        WikiPurposeExpander expander = new WikiPurposeExpander(
            new OkHttpClient(), new Gson());

        WikiPurposeExpander.UsesGrounding charging = expander.parseUses(
            "Trident of the swamp",
            "https://oldschool.runescape.wiki/w/Trident_of_the_swamp", wikiText);

        assertTrue(charging.getSource().getTitle().endsWith(" - Charging"));
        assertTrue(charging.getSource().getExcerpt().contains("1 x Death rune"));
        assertTrue(charging.getSource().getExcerpt().contains("5 x Fire rune"));
        assertTrue(charging.getSource().getExcerpt().contains("12,500 fire runes"));
        assertTrue(charging.getLinkedPages().isEmpty());
    }
}
