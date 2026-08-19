package com.gielinorguide;

import com.google.gson.Gson;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WikiSlayerTaskExpanderTest
{
    @Test
    public void extractsCombatAndLocationComparisonWithoutCoordinates()
    {
        String wikiText = "{{Infobox Slayer\n|name = Aberrant spectres\n}}\n" +
            "A [[nose peg]] is required. Use [[Protect from Magic]].\n" +
            "==Slayer Unlocks==\nUnlocks\n" +
            "==Location Comparison==\n{| class=\"wikitable\"\n!Location\n!Cannonable\n!Safespottable\n|-\n" +
            "|[[Stronghold Slayer Cave]]\n|{{Yes}}\n|{{No}}\n" +
            "|{{Map|2443,9785,title:Aberrant spectre}}\n|}\n" +
            "==Safespots==\n* Use the wall at the [[Slayer Tower]].\n";
        WikiSlayerTaskExpander expander = new WikiSlayerTaskExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("Slayer task/Aberrant spectres",
            "https://oldschool.runescape.wiki/w/Slayer_task/Aberrant_spectres", wikiText);

        assertTrue(source.getExcerpt().contains("nose peg"));
        assertTrue(source.getExcerpt().contains("Cannonable"));
        assertTrue(source.getExcerpt().contains("Stronghold Slayer Cave"));
        assertTrue(source.getExcerpt().contains("Slayer Tower"));
        assertFalse(source.getExcerpt().contains("2443"));
        assertFalse(source.getExcerpt().contains("9785"));
    }
}
