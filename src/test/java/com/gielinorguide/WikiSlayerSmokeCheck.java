package com.gielinorguide;

import com.google.gson.Gson;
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
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> resultRef = new AtomicReference<>();
        WikiClient client = new WikiClient(new OkHttpClient(), new Gson());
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
        System.out.println("Verified Slayer protection, combat, and location comparison without using OpenAI.");
    }

    private static void require(String excerpt, String expected)
    {
        if (!excerpt.contains(expected))
        {
            throw new IllegalStateException("Missing expected Slayer grounding: " + expected);
        }
    }
}
