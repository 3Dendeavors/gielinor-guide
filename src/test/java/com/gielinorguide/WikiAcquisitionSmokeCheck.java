package com.gielinorguide;

import com.google.gson.Gson;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;

/** Live, opt-in acquisition graph check. It never calls OpenAI. */
public final class WikiAcquisitionSmokeCheck
{
    private WikiAcquisitionSmokeCheck()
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
        WikiClient client = new WikiClient(httpClient, new Gson());
        Map<String, String> excerpts = fetch(client, "Soulreaper axe");
        requireContains(excerpts, "Soulreaper axe - Creation", "Leviathan's lure");
        requireContains(excerpts, "Leviathan's lure", "The Leviathan");
        requireContains(excerpts, "Siren's staff", "The Whisperer");
        requireContains(excerpts, "Executioner's axe head", "Vardorvis");
        requireContains(excerpts, "Eye of the Duke", "Duke Sucellus");

        excerpts = fetch(client, "Crystal armour seed");
        requireContains(excerpts, "Crystal armour seed - goal details", "Crystal body");
        requireContains(excerpts, "Crystal armour seed - goal details", "3 × Crystal armour seed");
        requireContains(excerpts, "Crystal armour seed - goal details", "150 × Crystal shard");
        requireContains(excerpts, "Crystal armour seed - goal details", "Reward Chest (The Gauntlet)");
        System.out.println("Verified Soulreaper component sources and full crystal armour " +
            "goal details without using OpenAI.");
    }

    private static Map<String, String> fetch(WikiClient client, String query) throws Exception
    {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> resultRef = new AtomicReference<>();
        client.search(query, true, result ->
        {
            resultRef.set(result);
            done.countDown();
        });
        if (!done.await(60, TimeUnit.SECONDS))
        {
            client.cancel();
            throw new IllegalStateException("Timed out while checking acquisition grounding for " + query);
        }
        WikiResult result = resultRef.get();
        if (result == null || !result.isAvailable())
        {
            throw new IllegalStateException("Acquisition grounding was unavailable for " + query);
        }
        Map<String, String> excerpts = new HashMap<>();
        for (WikiSource source : result.getSources())
        {
            excerpts.put(source.getTitle(), source.getExcerpt());
        }
        return excerpts;
    }

    private static void requireContains(Map<String, String> excerpts, String title, String text)
    {
        String excerpt = excerpts.get(title);
        if (excerpt == null || !excerpt.contains(text))
        {
            throw new IllegalStateException("Missing expected grounding: " + title + " -> " + text);
        }
    }
}
