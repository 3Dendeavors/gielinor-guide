package com.gielinorguide;

import com.google.gson.Gson;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;

/** Live, opt-in quest requirement check. It never calls OpenAI. */
public final class WikiQuestRequirementSmokeCheck
{
    private WikiQuestRequirementSmokeCheck()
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
        Map<String, String> excerpts = fetch(client, "At First Light");
        requireContains(excerpts, "At First Light - Requirements", "46 Hunter");
        requireContains(excerpts, "At First Light - Requirements", "30 Herblore");
        requireContains(excerpts, "At First Light - Requirements", "27 Construction");
        requireContains(excerpts, "At First Light - Requirements", "Children of the Sun");
        requireContains(excerpts, "At First Light - Requirements", "Eagles' Peak");
        requireContains(excerpts, "At First Light - Requirements", "Needle");

        excerpts = fetch(client, "Monkey Madness II");
        requireContains(excerpts, "Monkey Madness II - Requirements", "69 Slayer");
        requireContains(excerpts, "Monkey Madness II - Requirements", "60 Firemaking");
        requireContains(excerpts, "Monkey Madness II - Requirements", "Enlightened Journey");
        requireContains(excerpts, "Monkey Madness II - Requirements", "Watchtower");
        System.out.println("Verified quest requirements and items without using OpenAI.");
    }

    private static Map<String, String> fetch(WikiClient client, String title)
        throws Exception
    {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> resultRef = new AtomicReference<>();
        client.search(title, false, false, false, true, result ->
        {
            resultRef.set(result);
            done.countDown();
        });
        if (!done.await(60, TimeUnit.SECONDS))
        {
            client.cancel();
            throw new IllegalStateException(
                "Timed out while checking quest requirements for " + title);
        }
        WikiResult result = resultRef.get();
        if (result == null || !result.isAvailable())
        {
            throw new IllegalStateException(
                "Quest requirement grounding was unavailable for " + title);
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
            throw new IllegalStateException("Missing expected quest grounding: " +
                title + " -> " + text);
        }
    }
}
