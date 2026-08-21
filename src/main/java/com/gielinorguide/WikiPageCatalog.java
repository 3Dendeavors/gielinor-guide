package com.gielinorguide;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Small, reviewable routing index for common OSRS names and slang. This stores
 * page titles only; factual page text continues to come from the live Wiki.
 */
public final class WikiPageCatalog
{
    private static final Map<String, String> ALIASES;
    private static final Map<String, String> STRATEGY_PAGES;
    private static final Set<String> QUEST_PAGES;

    static
    {
        Map<String, String> aliases = new LinkedHashMap<>();

        register(aliases, "Grand Exchange", "grand exchange", "ge", "g e");
        register(aliases, "Lumbridge", "lumbridge", "lumby", "lummy");
        register(aliases, "Falador", "falador", "fally");
        register(aliases, "Nightmare Zone", "nightmare zone", "nmz");
        register(aliases, "Wintertodt", "wintertodt", "winterdote", "winderdote");
        register(aliases, "Barracuda Trials", "barracuda trials", "baracuda trials");
        register(aliases, "God Wars Dungeon", "god wars dungeon", "gwd");
        register(aliases, "Food/Fast foods", "triple eat", "triple eating",
            "combo eat", "combo eating", "double eat", "double eating");

        // Keep non-assignment Slayer questions on purpose-built evidence pages.
        // Register points before masters so a question containing both phrases
        // uses the point-optimisation page as its primary source.
        register(aliases, "Slayer reward point", "slayer points", "slayer point",
            "farm slayer points", "farming slayer points", "slayer point boosting",
            "slayer points boosting", "point boost slayer");
        register(aliases, "Slayer Master", "slayer master", "slayer masters",
            "best slayer master");
        register(aliases, "Mortimer", "mortimer", "mortimer slayer master");
        register(aliases, "Slayer helmet", "slayer helmet", "slayer helm");

        register(aliases, "Soulreaper axe", "soulreaper axe", "soul reaper axe");
        register(aliases, "Emberlight", "emberlight");
        register(aliases, "Pet", "pet", "pets", "cosmetic pet", "cosmetic pets",
            "follower pet", "follower pets", "easy pet", "easiest pet");
        register(aliases, "Revenant ether", "revenant ether", "rev ether", "revs ether");
        register(aliases, "Ancient shard", "ancient shard", "ancient shards");
        register(aliases, "Giant champion scroll", "giant champion scroll",
            "giant champion's scroll", "giant champions scroll");
        register(aliases, "Crystal armour seed", "full crystal armour", "full crystal armor",
            "crystal armour set", "crystal armor set", "crystal armour seed",
            "crystal armor seed", "crystal armour", "crystal armor");
        register(aliases, "Bow of faerdhinen", "bow of faerdhinen", "bowfa", "bofa");
        register(aliases, "Abyssal whip", "abyssal whip", "whip");
        register(aliases, "Dragon scimitar", "dragon scimitar", "dragon scim", "d scim", "dscim");
        register(aliases, "Amulet of fury", "amulet of fury", "fury ammy");
        register(aliases, "Berserker ring", "berserker ring", "b ring");
        register(aliases, "Ring of wealth", "ring of wealth");
        register(aliases, "Ring of dueling", "ring of dueling", "dueling ring");
        register(aliases, "Games necklace", "games necklace", "games neck");
        register(aliases, "Hellcat", "hellcat", "hell cat");
        register(aliases, "Fire cape", "fire cape");
        register(aliases, "Infernal cape", "infernal cape");

        register(aliases, "Monkey Madness II", "monkey madness ii", "monkey madness 2",
            "monkey madness two", "mmii", "mm 2", "mm2");
        register(aliases, "At First Light", "at first light", "first light quest");
        register(aliases, "Desert Treasure II", "desert treasure ii", "desert treasure 2",
            "desert treasure two", "dt 2", "dt2");
        register(aliases, "Dragon Slayer II", "dragon slayer ii", "dragon slayer 2",
            "dragon slayer two", "ds 2", "ds2");
        register(aliases, "Recipe for Disaster", "recipe for disaster", "rfd");
        register(aliases, "Song of the Elves", "song of the elves", "sote");
        register(aliases, "Sins of the Father", "sins of the father", "sotf");
        register(aliases, "While Guthix Sleeps", "while guthix sleeps", "wgs");

        Set<String> quests = new LinkedHashSet<>();
        Collections.addAll(quests, "Monkey Madness II", "At First Light",
            "Desert Treasure II", "Dragon Slayer II", "Recipe for Disaster",
            "Song of the Elves", "Sins of the Father", "While Guthix Sleeps");
        QUEST_PAGES = Collections.unmodifiableSet(quests);

        register(aliases, "Chambers of Xeric", "chambers of xeric", "cox");
        register(aliases, "Theatre of Blood", "theatre of blood", "theater of blood", "tob");
        register(aliases, "Tombs of Amascut", "tombs of amascut", "toa");
        register(aliases, "Corrupted Gauntlet", "corrupted gauntlet", "cg");
        register(aliases, "Moons of Peril", "moons of peril", "perilous moons");
        register(aliases, "Fortis Colosseum", "fortis colosseum", "colosseum", "colo");
        register(aliases, "Corporeal Beast", "corporeal beast", "corp");
        register(aliases, "Dagannoth Kings", "dagannoth kings", "dks");
        register(aliases, "Kalphite Queen", "kalphite queen", "kq");
        register(aliases, "King Black Dragon", "king black dragon", "kbd");
        register(aliases, "TzTok-Jad", "tztok jad", "jad");
        register(aliases, "Vorkath", "vorkath", "vork");
        register(aliases, "Zulrah", "zulrah");
        register(aliases, "Phantom Muspah", "phantom muspah", "muspah");
        register(aliases, "Tormented Demons", "tormented demons", "tds");
        register(aliases, "Demonic gorilla", "demonic gorillas", "demonic gorilla", "demonics");

        register(aliases, "Piety", "piety");
        register(aliases, "Rigour", "rigour", "rigor");
        register(aliases, "Augury", "augury");
        register(aliases, "Preserve", "preserve prayer");

        ALIASES = Collections.unmodifiableMap(aliases);

        Map<String, String> strategies = new LinkedHashMap<>();
        for (String page : new String[]{"Corporeal Beast", "Dagannoth Kings",
            "Kalphite Queen", "King Black Dragon", "Vorkath", "Zulrah",
            "Phantom Muspah", "Demonic gorilla"})
        {
            strategies.put(page, page + "/Strategies");
        }
        strategies.put("TzTok-Jad", "TzHaar Fight Cave/Strategies");
        strategies.put("Tormented Demons", "Tormented Demon/Strategies");
        strategies.put("Chambers of Xeric", "Chambers of Xeric/Strategies");
        strategies.put("Theatre of Blood", "Theatre of Blood/Strategies");
        strategies.put("Tombs of Amascut", "Tombs of Amascut/Strategies");
        STRATEGY_PAGES = Collections.unmodifiableMap(strategies);
    }

    private WikiPageCatalog()
    {
    }

    public static Optional<String> matchQuestion(String question)
    {
        String normalized = normalize(question);
        String bestPage = null;
        int bestAliasLength = -1;
        for (Map.Entry<String, String> entry : ALIASES.entrySet())
        {
            String alias = entry.getKey();
            if (containsPhrase(normalized, alias) && alias.length() > bestAliasLength)
            {
                bestPage = entry.getValue();
                bestAliasLength = alias.length();
            }
        }
        return Optional.ofNullable(bestPage);
    }

    public static String canonicalizeSubject(String subject)
    {
        String normalized = normalize(subject);
        String exact = ALIASES.get(normalized);
        if (exact != null)
        {
            return exact;
        }
        return matchQuestion(subject).orElse(subject.trim());
    }

    public static boolean hasStrategyPage(String canonicalPage)
    {
        return STRATEGY_PAGES.containsKey(canonicalPage);
    }

    public static String strategyPage(String canonicalPage)
    {
        return STRATEGY_PAGES.get(canonicalPage);
    }

    static boolean isCanonicalPage(String page)
    {
        return pagesForSmokeCheck().contains(page);
    }

    static boolean isRaidStrategyPage(String page)
    {
        return "Chambers of Xeric/Strategies".equals(page) ||
            "Theatre of Blood/Strategies".equals(page) ||
            "Tombs of Amascut/Strategies".equals(page);
    }

    static boolean isQuestPage(String page)
    {
        return QUEST_PAGES.contains(page);
    }

    static String addPreferredSectionAnchor(String page, String url)
    {
        if ("Soulreaper axe".equals(page))
        {
            return url + "#Creation";
        }
        if ("Food/Fast foods".equals(page))
        {
            return url + "#Combo_eating";
        }
        if ("Slayer reward point".equals(page))
        {
            return url + "#Obtaining_points";
        }
        return "Slayer helmet".equals(page) ? url + "#Creation" : url;
    }

    static Set<String> pagesForSmokeCheck()
    {
        Set<String> pages = new LinkedHashSet<>(ALIASES.values());
        pages.addAll(STRATEGY_PAGES.values());
        pages.add("Armour/Magic armour");
        pages.add("Armour/Ranged armour");
        pages.add("Armour/Melee armour");
        for (String skill : new String[]{"Attack", "Strength", "Defence", "Ranged",
            "Prayer", "Magic", "Runecraft", "Construction", "Hitpoints", "Agility",
            "Herblore", "Thieving", "Crafting", "Fletching", "Slayer", "Hunter",
            "Mining", "Smithing", "Fishing", "Cooking", "Firemaking", "Woodcutting",
            "Farming", "Sailing"})
        {
            pages.add(skill + " training");
        }
        return pages;
    }

    private static void register(Map<String, String> aliases, String page, String... values)
    {
        for (String value : values)
        {
            aliases.put(normalize(value), page);
        }
    }

    private static boolean containsPhrase(String text, String phrase)
    {
        return (" " + text + " ").contains(" " + phrase + " ");
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'').replaceAll("[^a-z0-9]+", " ").trim();
    }
}
