package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.Locale;

final class SemanticWikiQuery
{
    enum Intent
    {
        ACQUISITION,
        PURPOSE,
        COMPARISON,
        QUEST,
        DIARY,
        TRAINING,
        GENERAL
    }

    private final String query;
    private final Intent intent;

    private SemanticWikiQuery(String query, Intent intent)
    {
        this.query = query;
        this.intent = intent;
    }

    static SemanticWikiQuery parse(Gson gson, String json)
    {
        JsonObject object = gson.fromJson(json, JsonObject.class);
        String query = object == null || !object.has("query")
            ? "" : object.get("query").getAsString().trim();
        String intent = object == null || !object.has("intent")
            ? "" : object.get("intent").getAsString().trim();
        if (query.isEmpty())
        {
            throw new IllegalArgumentException("Semantic Wiki query was empty.");
        }
        try
        {
            return new SemanticWikiQuery(query,
                Intent.valueOf(intent.toUpperCase(Locale.ENGLISH)));
        }
        catch (IllegalArgumentException exception)
        {
            return new SemanticWikiQuery(query, Intent.GENERAL);
        }
    }

    String getQuery()
    {
        return query;
    }

    Intent getIntent()
    {
        return intent;
    }
}
