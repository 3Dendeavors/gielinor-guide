package com.gielinorguide;

import com.google.gson.Gson;
import java.util.List;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WikiAccessExpanderTest
{
    private final WikiAccessExpander expander = new WikiAccessExpander(
        new OkHttpClient(), new Gson());

    @Test
    public void discoversShortcutObjectFromAccessSection()
    {
        String wikiText = "==Transportation==\n" +
            "After [[Observatory Quest]], the [[Rocks (Observatory)|grapple shortcut]] " +
            "provides faster access if it has been unlocked.\n" +
            "Use a [[ring of dueling]] to reach Castle Wars.\n==History==\n";

        WikiAccessExpander.AccessGrounding access = expander.parseAccess(
            "Observatory", "https://oldschool.runescape.wiki/w/Observatory", wikiText);

        assertTrue(access.getSource().getExcerpt().contains("grapple shortcut"));
        assertEquals(1, access.getLinkedPages().size());
        assertEquals("Rocks (Observatory)", access.getLinkedPages().get(0));
    }

    @Test
    public void keepsPermanentUnlockDetailsFromLinkedPage()
    {
        String json = "{\"query\":{\"pages\":[{" +
            "\"title\":\"Rocks (Observatory)\"," +
            "\"fullurl\":\"https://oldschool.runescape.wiki/w/Rocks_(Observatory)\"," +
            "\"extract\":\"Bring a crossbow and mith grapple for the first trip. " +
            "The rope then remains in place forever.\"}]}}";

        List<WikiSource> sources = expander.linkedSources(json);

        assertEquals("Rocks (Observatory)", sources.get(0).getTitle());
        assertTrue(sources.get(0).getExcerpt().contains("crossbow and mith grapple"));
        assertTrue(sources.get(0).getExcerpt().contains("remains in place forever"));
    }
}
