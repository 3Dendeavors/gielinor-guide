package com.gielinorguide;

import com.google.gson.JsonObject;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OpenAiClientRequestTest
{
    @Test
    public void ordinaryRequestsKeepTheirExistingTextFormat()
    {
        JsonObject request = OpenAiClient.buildRequestJson("gpt-5.4", "instructions",
            Collections.emptyList());

        assertFalse(request.getAsJsonObject("text").has("format"));
        assertEquals("low", request.getAsJsonObject("text").get("verbosity").getAsString());
        assertEquals("none",
            request.getAsJsonObject("reasoning").get("effort").getAsString());
        assertEquals(650, request.get("max_output_tokens").getAsInt());
    }

    @Test
    public void semanticRouterUsesSmallStrictIntentSchema()
    {
        JsonObject request = OpenAiClient.buildWikiQueryPlanRequestJson("gpt-5.4",
            Collections.singletonList(new GuideMessage(GuideMessage.Role.USER,
                "I could really use a hand working toward Emberlight")));

        JsonObject format = request.getAsJsonObject("text").getAsJsonObject("format");
        assertEquals("wiki_query_plan", format.get("name").getAsString());
        assertTrue(format.get("strict").getAsBoolean());
        assertEquals(100, request.get("max_output_tokens").getAsInt());
        assertEquals("none",
            request.getAsJsonObject("reasoning").get("effort").getAsString());
    }
}
