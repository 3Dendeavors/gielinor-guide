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
}
