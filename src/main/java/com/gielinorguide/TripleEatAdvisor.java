package com.gielinorguide;

import java.util.Locale;

/** Supplies the exact, order-sensitive combo-eating sequence. */
final class TripleEatAdvisor
{
    boolean supports(String question)
    {
        String normalized = normalize(question);
        return normalized.contains("triple eat") ||
            normalized.contains("triple eating");
    }

    String answer(String playerContext)
    {
        String context = normalize(playerContext);
        String food = firstOwned(context, "manta ray", "anglerfish", "dark crab",
            "shark", "sea turtle", "tuna potato");
        String potion = firstOwned(context, "saradomin brew", "guthix rest");
        String comboFood = firstOwned(context, "cooked karambwan");

        String normalFood = food.isEmpty() ? "normal food" : food;
        String drink = potion.isEmpty() ? "a non-mix potion such as a Saradomin brew" : potion;
        String karambwan = comboFood.isEmpty() ? "cooked karambwan" : comboFood;

        return "Triple-eat in this exact order: " + normalFood + " → " + drink +
            " → " + karambwan + ". Click all three quickly in the same game tick.\n\n" +
            "- The potion goes in the middle; potion first is the wrong order.\n" +
            "- Keep the three items adjacent so you can click normal food, potion, then karambwan without moving far.";
    }

    private static String firstOwned(String context, String... candidates)
    {
        for (String candidate : candidates)
        {
            if (context.contains(candidate))
            {
                return candidate;
            }
        }
        return "";
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'').replaceAll("[^a-z0-9]+", " ").trim();
    }
}
