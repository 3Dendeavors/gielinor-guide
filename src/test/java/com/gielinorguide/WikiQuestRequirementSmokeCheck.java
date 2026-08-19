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
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> resultRef = new AtomicReference<>();
        WikiClient client = new WikiClient(new OkHttpClient(), new Gson());
        client.search("At First Light", false, false, false, true, result ->
        {
            resultRef.set(result);
            done.countDown();
        });
        if (!done.await(60, TimeUnit.SECONDS))
        {
            client.cancel();
            throw new IllegalStateException("Timed out while checking quest requirements");
        }
        WikiResult result = resultRef.get();
        if (result == null || !result.isAvailable())
        {
            throw new IllegalStateException("Quest requirement grounding was unavailable");
        }
        Map<String, String> excerpts = new HashMap<>();
        for (WikiSource source : result.getSources())
        {
            excerpts.put(source.getTitle(), source.getExcerpt());
        }
        requireContains(excerpts, "At First Light - Requirements", "46 Hunter");
        requireContains(excerpts, "At First Light - Requirements", "30 Herblore");
        requireContains(excerpts, "At First Light - Requirements", "27 Construction");
        requireContains(excerpts, "At First Light - Requirements", "Children of the Sun");
        requireContains(excerpts, "At First Light - Requirements", "Eagles' Peak");
        requireContains(excerpts, "At First Light - Requirements", "Needle");
        System.out.println("Verified At First Light requirements and items without using OpenAI.");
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
