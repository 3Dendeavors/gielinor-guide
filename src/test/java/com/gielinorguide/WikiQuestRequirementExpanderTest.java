package com.gielinorguide;

import com.google.gson.Gson;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class WikiQuestRequirementExpanderTest
{
    @Test
    public void parsesQuestDetailsRequirementsAndItems()
    {
        String wikiText = "{{Quest details\n" +
            "|requirements = * {{SCP|Hunter|46|link=yes}} {{Boostable|no}} {{Questreqstart|yes}}\n" +
            "* Completion of [[Children of the Sun]]\n" +
            "|items = * [[Needle]]\n* [[Hammer]]\n" +
            "|recommended = * [[Stamina potion]]\n}}";
        WikiQuestRequirementExpander expander = new WikiQuestRequirementExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("At First Light",
            "https://oldschool.runescape.wiki/w/At_First_Light", wikiText);

        assertTrue(source.getExcerpt().contains("46 Hunter (not boostable) (required to start)"));
        assertTrue(source.getExcerpt().contains("Children of the Sun"));
        assertTrue(source.getExcerpt().contains("Needle"));
        assertTrue(source.getExcerpt().contains("Hammer"));
    }

    @Test
    public void parsesMortimersCurrentSailingQuestGate()
    {
        String wikiText = "{{Quest details\n" +
            "|requirements = * {{SCP|Sailing|62|link=yes}} {{Boostable|no}}\n" +
            "* {{SCP|Crafting|60|link=yes}} {{Boostable|no}}\n" +
            "* {{SCP|Runecraft|47|link=yes}} {{Boostable|no}}\n" +
            "* {{SCP|Mining|53|link=yes}} {{Boostable|no}}\n" +
            "* Completion of [[Pandemonium]]\n" +
            "|items = * A [[raft]] or [[skiff]]\n}}";
        WikiQuestRequirementExpander expander = new WikiQuestRequirementExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("Fallen From Grace",
            "https://oldschool.runescape.wiki/w/Fallen_From_Grace", wikiText);

        assertTrue(source.getExcerpt().contains("62 Sailing (not boostable)"));
        assertTrue(source.getExcerpt().contains("60 Crafting (not boostable)"));
        assertTrue(source.getExcerpt().contains("47 Runecraft (not boostable)"));
        assertTrue(source.getExcerpt().contains("53 Mining (not boostable)"));
        assertTrue(source.getExcerpt().contains("Pandemonium"));
    }
}
