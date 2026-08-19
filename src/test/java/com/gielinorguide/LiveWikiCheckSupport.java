package com.gielinorguide;

import okhttp3.OkHttpClient;

final class LiveWikiCheckSupport
{
    private LiveWikiCheckSupport()
    {
    }

    static void close(OkHttpClient client)
    {
        client.dispatcher().cancelAll();
        client.connectionPool().evictAll();
        client.dispatcher().executorService().shutdownNow();
    }
}
