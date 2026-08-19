package com.gielinorguide;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GroundedAnswerParserTest
{
    private final GroundedAnswerParser parser = new GroundedAnswerParser(new Gson());
    private final EvidenceCatalog catalog = EvidenceCatalog.create(
        new WikiResult(Arrays.asList(new WikiSource("Fast foods", "https://example.test",
            "Combo eating is done by eating a normal food, then drinking a potion, then eating a cooked karambwan.")), true),
        "Inventory: Manta ray x2; Saradomin brew(4) x1; Cooked karambwan x3",
        Collections.emptyList(), new TravelResolver());

    @Test
    public void acceptsExactEvidenceAndRemovesCitationData()
    {
        String json = "{\"statements\":[{" +
            "\"text\":\"Eat a manta ray, then drink the Saradomin brew, then eat the cooked karambwan.\"," +
            "\"evidence\":[" +
            "{\"source_id\":\"W1\",\"quote\":\"eating a normal food, then drinking a potion, then eating a cooked karambwan\"}," +
            "{\"source_id\":\"P1\",\"quote\":\"Manta ray x2; Saradomin brew(4) x1; Cooked karambwan x3\"}]}]}";

        String answer = parser.parse(json, catalog);
        assertTrue(answer.startsWith("Eat a manta ray, then drink the Saradomin brew"));
        assertFalse(answer.contains("source_id"));
        assertFalse(answer.contains("quote"));
    }

    @Test
    public void rejectsAQuoteThatDoesNotExistInTheClaimedSource()
    {
        String json = "{\"statements\":[{" +
            "\"text\":\"Drink the potion first.\"," +
            "\"evidence\":[{\"source_id\":\"W1\",\"quote\":\"drink the potion first\"}]}]}";

        assertEquals("I couldn't verify a reliable answer from the supplied sources, so I won't guess.",
            parser.parse(json, catalog));
    }

    @Test
    public void rejectsAnOrderedClaimSupportedOnlyByAnUnorderedList()
    {
        EvidenceCatalog unordered = EvidenceCatalog.create(new WikiResult(Arrays.asList(
            new WikiSource("Food", "https://example.test",
                "Useful items include a manta ray, a potion, and a cooked karambwan.")), true),
            "", Collections.emptyList(), new TravelResolver());
        String json = "{\"statements\":[{" +
            "\"text\":\"Use the potion first, then the manta ray, then the karambwan.\"," +
            "\"evidence\":[{\"source_id\":\"W1\",\"quote\":\"a manta ray, a potion, and a cooked karambwan\"}]}]}";

        assertEquals("I couldn't verify a reliable answer from the supplied sources, so I won't guess.",
            parser.parse(json, unordered));
    }

    @Test
    public void rejectsASequenceThatReversesTheQuotedOrder()
    {
        String json = "{\"statements\":[{" +
            "\"text\":\"Drink a potion first, then eat normal food, then eat a cooked karambwan.\"," +
            "\"evidence\":[{\"source_id\":\"W1\",\"quote\":\"eating a normal food, then drinking a potion, then eating a cooked karambwan\"}]}]}";

        assertEquals("I couldn't verify a reliable answer from the supplied sources, so I won't guess.",
            parser.parse(json, catalog));
    }

    @Test
    public void permitsAnExplicitUncertaintyStatementWithoutEvidence()
    {
        String json = "{\"statements\":[{" +
            "\"text\":\"I couldn't verify the correct order from these sources.\"," +
            "\"evidence\":[]}]}";

        assertEquals("I couldn't verify the correct order from these sources.",
            parser.parse(json, catalog));
    }
}
