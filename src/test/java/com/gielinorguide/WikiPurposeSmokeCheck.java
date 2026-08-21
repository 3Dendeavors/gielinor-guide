package com.gielinorguide;

import com.google.gson.Gson;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;

/** Live, opt-in linked-use check. It never calls OpenAI. */
public final class WikiPurposeSmokeCheck
{
    private WikiPurposeSmokeCheck()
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
        WikiResult result = fetch(client, "Revenant ether");
        Map<String, String> excerpts = new HashMap<>();
        for (WikiSource source : result.getSources())
        {
            excerpts.put(source.getTitle(), source.getExcerpt());
        }
        requireContains(excerpts, "Revenant ether - Uses", "Bracelet of ethereum");
        requireContains(excerpts, "Revenant ether - Uses", "Ursine chainmace");
        requireContains(excerpts, "Bracelet of ethereum", "reduced by 75%");
        requireContains(excerpts, "Bracelet of ethereum", "16,000");
        requirePresent(excerpts, "Craw's bow");
        requirePresent(excerpts, "Webweaver bow");
        requirePresent(excerpts, "Thammaron's sceptre");
        requirePresent(excerpts, "Accursed sceptre");
        requirePresent(excerpts, "Viggora's chainmace");
        requirePresent(excerpts, "Ursine chainmace");

        WikiResult ancient = fetch(client, "Ancient shard");
        Map<String, String> ancientExcerpts = new HashMap<>();
        for (WikiSource source : ancient.getSources())
        {
            ancientExcerpts.put(source.getTitle(), source.getExcerpt());
        }
        requireContains(ancientExcerpts, "Ancient shard - Purpose", "Darklight");
        requireContains(ancientExcerpts, "Ancient shard - Purpose", "333 charges");
        requireContains(ancientExcerpts, "Ancient shard - Purpose", "transportation");
        requirePresent(ancientExcerpts, "Arclight");
        System.out.println("Verified revenant-ether and ancient-shard purpose grounding without using OpenAI.");
    }

    private static WikiResult fetch(WikiClient client, String page) throws Exception
    {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<WikiResult> resultRef = new AtomicReference<>();
        client.search(page, false, true, result ->
        {
            resultRef.set(result);
            done.countDown();
        });
        if (!done.await(60, TimeUnit.SECONDS))
        {
            client.cancel();
            throw new IllegalStateException("Timed out while checking purpose for " + page);
        }
        WikiResult result = resultRef.get();
        if (result == null || !result.isAvailable())
        {
            throw new IllegalStateException("Purpose grounding was unavailable for " + page);
        }
        return result;
    }

    private static void requirePresent(Map<String, String> excerpts, String title)
    {
        if (!excerpts.containsKey(title))
        {
            throw new IllegalStateException("Missing linked-use page: " + title);
        }
    }

    private static void requireContains(Map<String, String> excerpts, String title, String text)
    {
        String excerpt = excerpts.get(title);
        if (excerpt == null || !excerpt.contains(text))
        {
            throw new IllegalStateException("Missing expected purpose grounding: " +
                title + " -> " + text);
        }
    }
}
