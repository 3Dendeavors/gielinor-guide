package com.gielinorguide;

import com.google.gson.Gson;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WikiDiaryExpanderTest
{
    @Test
    public void extractsOnlyRequestedTierTasksAndRequirements()
    {
        String wikiText = "==Easy==\n{|\n|1. Easy task\n|}\n" +
            "==Hard==\n{| class=\"diary-table\"\n!Task\n!Requirements\n|-\n" +
            "|1. Make a [[Waka canoe]] near [[Edgeville]].\n|\n" +
            "*{{SCP|Woodcutting|57|link=y}}\n*Any [[axe]]\n|-\n" +
            "|2. Pray at the altar with [[Smite]] active.\n|\n" +
            "*{{SCP|Prayer|52|link=y}} {{Boostable|n}}\n|}\n" +
            "===Rewards===\nReward text\n==Elite==\n{|\n|1. Elite task\n|}";
        WikiDiaryExpander expander = new WikiDiaryExpander(
            new OkHttpClient(), new Gson());

        WikiSource source = expander.parse("Varrock Diary",
            "https://oldschool.runescape.wiki/w/Varrock_Diary", wikiText, "Hard");

        assertTrue(source.getExcerpt().contains("1. Make a Waka canoe near Edgeville"));
        assertTrue(source.getExcerpt().contains("Woodcutting 57"));
        assertTrue(source.getExcerpt().contains("Prayer 52 (not boostable)"));
        assertFalse(source.getExcerpt().contains("Easy task"));
        assertFalse(source.getExcerpt().contains("Elite task"));
        assertFalse(source.getExcerpt().contains("Reward text"));
        assertTrue(source.getUrl().endsWith("#Hard"));
    }
}
