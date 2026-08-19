package com.gielinorguide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class GroundedAnswerParser
{
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
        "the", "and", "for", "with", "that", "this", "from", "into", "your", "you",
        "use", "using", "then", "after", "before", "first", "second", "last", "can",
        "should", "will", "are", "is", "was", "were", "have", "has", "its", "they",
        "them", "all", "one", "two", "three", "each", "when", "while", "only"));
    private static final Set<String> ORDER_CUES = new HashSet<>(Arrays.asList(
        "then", "before", "after", "first", "second", "third", "last", "middle", "order",
        "sequence", "followed"));

    private final Gson gson;

    GroundedAnswerParser(Gson gson)
    {
        this.gson = gson;
    }

    String parse(String json, EvidenceCatalog catalog)
    {
        JsonObject root;
        try
        {
            root = gson.fromJson(json, JsonObject.class);
        }
        catch (RuntimeException exception)
        {
            return unverifiedAnswer();
        }
        JsonArray statements = root == null ? null : array(root.get("statements"));
        if (statements == null || statements.size() == 0)
        {
            return unverifiedAnswer();
        }

        List<String> verified = new ArrayList<>();
        int rejected = 0;
        for (JsonElement element : statements)
        {
            JsonObject statement = object(element);
            String text = statement == null ? "" : string(statement.get("text")).trim();
            List<Citation> citations = citations(statement == null ? null :
                array(statement.get("evidence")));
            if (isVerified(text, citations, catalog))
            {
                verified.add(text);
            }
            else
            {
                rejected++;
            }
        }

        if (verified.isEmpty())
        {
            return unverifiedAnswer();
        }
        StringBuilder answer = new StringBuilder(verified.get(0));
        for (int i = 1; i < verified.size(); i++)
        {
            answer.append("\n- ").append(verified.get(i));
        }
        if (rejected > 0)
        {
            answer.append("\n\nI left out ").append(rejected)
                .append(rejected == 1 ? " detail" : " details")
                .append(" because the supplied evidence did not support ")
                .append(rejected == 1 ? "it." : "them.");
        }
        return answer.toString();
    }

    private static boolean isVerified(String text, List<Citation> citations,
        EvidenceCatalog catalog)
    {
        if (text.isEmpty())
        {
            return false;
        }
        if (citations.isEmpty())
        {
            String normalized = normalize(text);
            return normalized.startsWith("i could not verify") ||
                normalized.startsWith("i couldn't verify") ||
                normalized.startsWith("i couldn t verify") ||
                normalized.startsWith("the supplied sources do not establish");
        }
        StringBuilder quotedEvidence = new StringBuilder();
        for (Citation citation : citations)
        {
            if (!catalog.containsQuote(citation.sourceId, citation.quote))
            {
                return false;
            }
            quotedEvidence.append(' ').append(citation.quote);
        }
        if (!hasTopicalOverlap(text, quotedEvidence.toString()))
        {
            return false;
        }
        if (!looksSequential(text))
        {
            return true;
        }
        for (Citation citation : citations)
        {
            if (looksSequential(citation.quote) &&
                preservesSharedTermOrder(text, citation.quote))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean hasTopicalOverlap(String text, String evidence)
    {
        Set<String> evidenceWords = contentWords(evidence);
        for (String word : contentWords(text))
        {
            if (evidenceWords.contains(word))
            {
                return true;
            }
        }
        return false;
    }

    private static Set<String> contentWords(String value)
    {
        Set<String> result = new HashSet<>();
        for (String word : normalize(value).split(" "))
        {
            if (word.length() >= 3 && !STOP_WORDS.contains(word))
            {
                result.add(word);
            }
        }
        return result;
    }

    private static boolean hasOrderCue(String value)
    {
        Set<String> words = new HashSet<>(Arrays.asList(normalize(value).split(" ")));
        for (String cue : ORDER_CUES)
        {
            if (words.contains(cue))
            {
                return true;
            }
        }
        return value != null && (value.contains("->") || value.contains("\u2192"));
    }

    private static boolean looksSequential(String value)
    {
        if (hasOrderCue(value))
        {
            return true;
        }
        String normalized = normalize(value);
        return value != null && value.chars().filter(character -> character == ',').count() >= 2 &&
            normalized.matches("^(?:eat|drink|click|switch|attack|move|activate|deactivate|equip|use)\\b.*");
    }

    private static boolean preservesSharedTermOrder(String statement, String evidence)
    {
        List<String> statementWords = orderedContentWords(statement);
        List<String> evidenceWords = orderedContentWords(evidence);
        List<String> shared = new ArrayList<>();
        Set<String> evidenceSet = new HashSet<>(evidenceWords);
        for (String word : statementWords)
        {
            if (evidenceSet.contains(word) && !shared.contains(word))
            {
                shared.add(word);
            }
        }
        if (shared.size() < 2)
        {
            return true;
        }
        int previousIndex = -1;
        for (String word : shared)
        {
            int index = evidenceWords.indexOf(word);
            if (index <= previousIndex)
            {
                return false;
            }
            previousIndex = index;
        }
        return true;
    }

    private static List<String> orderedContentWords(String value)
    {
        List<String> result = new ArrayList<>();
        for (String word : normalize(value).split(" "))
        {
            if (word.length() >= 3 && !STOP_WORDS.contains(word))
            {
                result.add(word);
            }
        }
        return result;
    }

    private static List<Citation> citations(JsonArray array)
    {
        List<Citation> result = new ArrayList<>();
        if (array == null)
        {
            return result;
        }
        for (JsonElement element : array)
        {
            JsonObject citation = object(element);
            if (citation != null)
            {
                result.add(new Citation(string(citation.get("source_id")),
                    string(citation.get("quote"))));
            }
        }
        return result;
    }

    private static String unverifiedAnswer()
    {
        return "I couldn't verify a reliable answer from the supplied sources, so I won't guess.";
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'').replaceAll("[^a-z0-9']+", " ").trim();
    }

    private static String string(JsonElement element)
    {
        return element == null || element.isJsonNull() || !element.isJsonPrimitive()
            ? "" : element.getAsString();
    }

    private static JsonArray array(JsonElement element)
    {
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
    }

    private static JsonObject object(JsonElement element)
    {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    static final class Citation
    {
        private final String sourceId;
        private final String quote;

        Citation(String sourceId, String quote)
        {
            this.sourceId = sourceId == null ? "" : sourceId;
            this.quote = quote == null ? "" : quote;
        }

        String getSourceId()
        {
            return sourceId;
        }

        String getQuote()
        {
            return quote;
        }
    }
}
