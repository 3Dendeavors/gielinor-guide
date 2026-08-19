package com.gielinorguide;

import com.google.gson.Gson;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;

/** Live, opt-in Slayer guide check. It never calls OpenAI. */
public final class WikiSlayerSmokeCheck
{
    private WikiSlayerSmokeCheck()
    {
    }

    public static void main(String[] args) throws Exception
    {
        OkHttpClient httpClient = new OkHttpClient();
        try
        {
            run(httpClient);
        }
        finally
        {
            LiveWikiCheckSupport.close(httpClient);
        }
    }

    private static void run(OkHttpClient httpClient) throws Exception
    {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> resultRef = new AtomicReference<>();
        WikiClient client = new WikiClient(httpClient, new Gson());
        client.search("Slayer task/Aberrant spectres", result ->
        {
            resultRef.set(result);
            done.countDown();
        });
        if (!done.await(60, TimeUnit.SECONDS))
        {
            client.cancel();
            throw new IllegalStateException("Timed out while checking Slayer task guidance");
        }
        WikiResult result = resultRef.get();
        if (result == null || !result.isAvailable() || result.getSources().isEmpty())
        {
            throw new IllegalStateException("Slayer task grounding was unavailable");
        }
        StringBuilder grounding = new StringBuilder();
        for (WikiSource source : result.getSources())
        {
            grounding.append(source.getExcerpt()).append('\n');
        }
        String excerpt = grounding.toString();
        require(excerpt, "nose peg");
        require(excerpt, "Protect from Magic");
        require(excerpt, "Stronghold Slayer Cave");
        require(excerpt, "Location Comparison");
        require(excerpt, "Safespottable");
        require(excerpt, "elemental weakness");
        require(excerpt, "Air");
        require(excerpt, "Slayer ring");
        require(excerpt, "transportation");
        LocationResolver locationResolver = new LocationResolver();
        List<VerifiedLocation> destinations =
            locationResolver.resolveMentions(result.asGroundingText());
        SlayerAnswerGuard.Result guarded = new SlayerAnswerGuard(
            locationResolver, new TravelResolver()).enforce(
            "I couldn't verify their location, weaknesses, or route, so I won't guess.",
            "- Equipment: Nose peg, Trident of the swamp\n" +
                "- Task: Aberrant Spectres\n- Remaining: 10\n" +
                "- Assigned area: none specified by RuneLite",
            result, destinations);
        require(guarded.getAnswer(), "Slayer Tower");
        require(guarded.getAnswer(), "From Canifis");
        require(guarded.getAnswer(), "61 Agility spiked chain");
        require(guarded.getAnswer(), "Air (50%)");
        require(guarded.getAnswer(), "Protect from Magic");
        if (guarded.getDestinations().isEmpty())
        {
            throw new IllegalStateException("Slayer fallback did not provide a route target");
        }
        System.out.println("Verified Slayer protection, weakness, location comparison, and travel guidance without using OpenAI.");
    }

    private static void require(String excerpt, String expected)
    {
        if (!excerpt.contains(expected))
        {
            throw new IllegalStateException("Missing expected Slayer grounding: " + expected);
        }
    }
}
