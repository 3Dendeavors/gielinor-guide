package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class OpenAiResponseParser
{
    private final Gson gson;

    public OpenAiResponseParser(Gson gson)
    {
        this.gson = gson;
    }

    public String parse(String json)
    {
        JsonObject root;
        try
        {
            root = gson.fromJson(json, JsonObject.class);
        }
        catch (RuntimeException exception)
        {
            throw new IllegalArgumentException("OpenAI returned an unreadable response.", exception);
        }
        if (root == null)
        {
            throw new IllegalArgumentException("OpenAI returned an empty response.");
        }

        JsonObject error = objectValue(root.get("error"));
        if (error != null)
        {
            String message = stringValue(error.get("message"));
            throw new IllegalArgumentException(message.isEmpty() ? "OpenAI rejected the request." : message);
        }

        StringBuilder text = new StringBuilder();
        append(text, stringValue(root.get("output_text")));

        JsonArray output = arrayValue(root.get("output"));
        if (output != null)
        {
            for (JsonElement itemElement : output)
            {
                JsonObject item = objectValue(itemElement);
                if (item == null)
                {
                    continue;
                }
                if (!"message".equals(stringValue(item.get("type"))))
                {
                    continue;
                }
                JsonArray content = arrayValue(item.get("content"));
                if (content == null)
                {
                    continue;
                }
                for (JsonElement contentElement : content)
                {
                    JsonObject part = objectValue(contentElement);
                    if (part == null)
                    {
                        continue;
                    }
                    String type = stringValue(part.get("type"));
                    if ("output_text".equals(type))
                    {
                        append(text, stringValue(part.get("text")));
                    }
                    else if ("refusal".equals(type))
                    {
                        append(text, stringValue(part.get("refusal")));
                    }
                }
            }
        }

        if (text.length() == 0)
        {
            throw new IllegalArgumentException("OpenAI returned no readable answer.");
        }
        return text.toString();
    }

    private static void append(StringBuilder target, String value)
    {
        if (value.isEmpty())
        {
            return;
        }
        if (target.length() > 0)
        {
            target.append('\n');
        }
        target.append(value);
    }

    private static String stringValue(JsonElement element)
    {
        return element == null || element.isJsonNull() || !element.isJsonPrimitive()
            ? "" : element.getAsString();
    }

    private static JsonObject objectValue(JsonElement element)
    {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonArray arrayValue(JsonElement element)
    {
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
    }
}
