package com.gielinorguide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.runelite.api.coords.WorldPoint;

public final class LocationResolver
{
    private final Map<String, VerifiedLocation> locations;

    public LocationResolver()
    {
        Map<String, VerifiedLocation> initial = new LinkedHashMap<>();
        add(initial, new VerifiedLocation(
            "falador-hairdresser",
            "Falador Hairdresser",
            Arrays.asList("falador hairdresser", "hairdresser", "barber shop", "hairdresser salon"),
            new WorldPoint(2945, 3380, 0),
            "The Hairdresser is in the salon north of Falador's western bank. Hair and beard changes are free.",
            "https://oldschool.runescape.wiki/w/Hairdresser"));
        add(initial, new VerifiedLocation(
            "makeover-mage",
            "Makeover Mage",
            Arrays.asList("makeover mage", "make-over mage", "makeover mage's house"),
            new WorldPoint(2918, 3322, 0),
            "The Makeover Mage is south-west of Falador and traditionally handles skin colour and body type changes.",
            "https://oldschool.runescape.wiki/w/Makeover_Mage"));
        add(initial, new VerifiedLocation(
            "thessalia",
            "Thessalia's Fine Clothes",
            Arrays.asList("thessalia", "thessalia's", "thessalias", "fine clothes"),
            new WorldPoint(3206, 3416, 0),
            "Thessalia is in her clothes shop by Varrock Square and traditionally handles default clothing changes.",
            "https://oldschool.runescape.wiki/w/Thessalia"));
        add(initial, new VerifiedLocation(
            "king-narnode-shareen",
            "King Narnode Shareen",
            Arrays.asList("king narnode", "narnode shareen", "monkey madness ii start", "monkey madness 2 start"),
            new WorldPoint(2466, 3496, 0),
            "King Narnode Shareen starts Monkey Madness II inside the Grand Tree. The OSRS Wiki map data verifies this destination at 2466, 3496, plane 0.",
            "https://oldschool.runescape.wiki/w/King_Narnode_Shareen"));
        add(initial, new VerifiedLocation(
            "grand-exchange",
            "Grand Exchange",
            Arrays.asList("grand exchange", "grand exch", "ge", "g.e.", "g e", "varrock ge"),
            new WorldPoint(3165, 3490, 0),
            "The Grand Exchange is north-west of Varrock. The OSRS Wiki map data verifies this destination at 3165, 3490, plane 0.",
            "https://oldschool.runescape.wiki/w/Grand_Exchange"));
        add(initial, new VerifiedLocation(
            "falador",
            "Falador",
            Arrays.asList("falador", "fally", "city of the white knights"),
            new WorldPoint(3000, 3360, 0),
            "The OSRS Wiki location map verifies Falador at 3000, 3360, plane 0. Falador Teleport, charged rings of wealth, and skills necklaces are listed transport options.",
            "https://oldschool.runescape.wiki/w/Falador"));
        add(initial, new VerifiedLocation(
            "storm-tempor",
            "The Storm Tempor",
            Arrays.asList("storm tempor", "the tempor tantrum", "tempor tantrum"),
            new WorldPoint(3082, 2878, 0),
            "The OSRS Wiki Ocean map verifies The Storm Tempor at 3082, 2878. The Tempor Tantrum Barracuda Trial requires 30 Sailing.",
            "https://oldschool.runescape.wiki/w/The_Storm_Tempor"));
        add(initial, new VerifiedLocation(
            "backwater",
            "Backwater",
            Arrays.asList("backwater", "the jubbly jive", "jubbly jive"),
            new WorldPoint(2349, 3002, 0),
            "The OSRS Wiki Ocean map verifies Backwater at 2349, 3002. The Jubbly Jive Barracuda Trial requires 55 Sailing.",
            "https://oldschool.runescape.wiki/w/Backwater"));
        add(initial, new VerifiedLocation(
            "porth-gwenith",
            "Porth Gwenith",
            Arrays.asList("porth gwenith", "the gwenith glide", "gwenith glide"),
            new WorldPoint(2163, 3483, 0),
            "The OSRS Wiki Ocean map verifies Porth Gwenith at 2163, 3483. The Gwenith Glide Barracuda Trial requires 72 Sailing and Regicide.",
            "https://oldschool.runescape.wiki/w/Porth_Gwenith"));
        add(initial, new VerifiedLocation(
            "lumbridge",
            "Lumbridge",
            Arrays.asList("lumbridge", "lumby", "lummy", "lumb"),
            new WorldPoint(3188, 3220, 0),
            "The OSRS Wiki location map verifies Lumbridge at 3188, 3220, plane 0.",
            "https://oldschool.runescape.wiki/w/Lumbridge"));
        add(initial, new VerifiedLocation(
            "nightmare-zone",
            "Nightmare Zone",
            Arrays.asList("nightmare zone", "nmz", "dom onions cave", "dom onion cave"),
            new WorldPoint(2605, 3115, 0),
            "The OSRS Wiki map verifies the Nightmare Zone north-west of Yanille bank at 2605, 3115, plane 0. NMZ is its common abbreviation.",
            "https://oldschool.runescape.wiki/w/Nightmare_Zone"));
        add(initial, new VerifiedLocation(
            "observatory",
            "Observatory",
            Arrays.asList("observatory", "observatory quest", "observatory dungeon"),
            new WorldPoint(2441, 3162, 0),
            "The OSRS Wiki map verifies the Observatory at 2441, 3162, plane 0. Its transportation section recommends a ring of dueling to Castle Wars then going north, or Ourania Teleport then going south.",
            "https://oldschool.runescape.wiki/w/Observatory"));
        add(initial, new VerifiedLocation(
            "skavid-map-city-guards",
            "Skavid map city guards",
            Arrays.asList(
                "skavid map",
                "skavid map guard",
                "skavid map guards",
                "city guard near keef",
                "city guards near keef",
                "city guards next to keef",
                "gu'tanoth city guard",
                "gu'tanoth city guards",
                "ogre city guard in gu'tanoth",
                "ogre city guards in gu'tanoth"),
            new WorldPoint(2541, 3029, 0),
            "The OSRS Wiki verifies the Skavid map guards near Keef at 2541, 3029 and 2541, 3034, plane 0. During Watchtower, first assemble the Ogre relic to enter Gu'Tanoth, then bring a rock cake, 20 coins, and a death rune to reach the guards and receive the map. Only after Watchtower is completed can a lost map be reclaimed without the relic, rock cake, or death rune; the four-bridge route still costs 20 coins.",
            "https://oldschool.runescape.wiki/w/Skavid_map"));
        add(initial, new VerifiedLocation(
            "brimhaven-dungeon",
            "Brimhaven Dungeon",
            Arrays.asList("brimhaven dungeon", "brimhaven dungeon entrance"),
            new WorldPoint(2704, 9431, 0),
            new WorldPoint(2744, 3155, 0),
            "The OSRS Wiki verifies the metal-dragon area inside Brimhaven Dungeon and the surface entrance west of Brimhaven. Shortest Path must route to the surface entrance at 2744, 3155 rather than the underground objective.",
            "https://oldschool.runescape.wiki/w/Brimhaven_Dungeon"));
        add(initial, new VerifiedLocation(
            "slayer-tower",
            "Slayer Tower",
            Arrays.asList("slayer tower", "morytania slayer tower", "viggora's folly"),
            new WorldPoint(3421, 3537, 0),
            "The OSRS Wiki Slayer ring teleport table verifies 3421, 3537 beside the main Slayer Tower entrance. The tower is north-west of Canifis. A ring of dueling is not a Slayer ring and does not teleport here.",
            "https://oldschool.runescape.wiki/w/Slayer_ring#Teleports"));
        add(initial, new VerifiedLocation(
            "stronghold-slayer-cave",
            "Stronghold Slayer Cave",
            Arrays.asList("stronghold slayer cave", "stronghold slayer dungeon", "nieve's cave", "nieve cave"),
            new WorldPoint(2428, 3425, 0),
            "The OSRS Wiki transportation map verifies the cave entrance at 2428, 3425 beside Nieve, south-west of the Tree Gnome Stronghold spirit tree. A ring of dueling does not teleport here.",
            "https://oldschool.runescape.wiki/w/Stronghold_Slayer_Cave#Transportation"));
        add(initial, new VerifiedLocation(
            "corporeal-beast",
            "Corporeal Beast",
            Arrays.asList("corporeal beast", "corp beast", "corp", "corporal beast"),
            new WorldPoint(3203, 3681, 0),
            "The OSRS Wiki map verifies Corporeal Beast's Lair entrance at 3203, 3681, plane 0. A games necklace teleports directly to its small safe room.",
            "https://oldschool.runescape.wiki/w/Corporeal_Beast"));
        locations = Collections.unmodifiableMap(initial);
    }

    private static void add(Map<String, VerifiedLocation> target, VerifiedLocation location)
    {
        target.put(location.getId(), location);
    }

    public Collection<VerifiedLocation> all()
    {
        return locations.values();
    }

    public VerifiedLocation byId(String id)
    {
        return locations.get(id);
    }

    public List<VerifiedLocation> resolveMentions(String text)
    {
        Map<String, VerifiedLocation> resolved = new LinkedHashMap<>();
        Map<String, Integer> positions = new LinkedHashMap<>();
        String normalized = normalize(text);
        for (VerifiedLocation location : locations.values())
        {
            int position = phraseIndex(normalized, normalize(location.getName()));
            if (position >= 0)
            {
                resolved.put(location.getId(), location);
                positions.put(location.getId(), position);
            }
            for (String alias : location.getAliases())
            {
                int aliasPosition = phraseIndex(normalized, normalize(alias));
                if (aliasPosition >= 0 &&
                    (!positions.containsKey(location.getId()) ||
                        aliasPosition < positions.get(location.getId())))
                {
                    resolved.put(location.getId(), location);
                    positions.put(location.getId(), aliasPosition);
                }
            }
        }
        // Prefer a specific verified place over its containing city when both names
        // appear in the same phrase (for example, "Falador Hairdresser").
        if (resolved.size() > 1 && resolved.containsKey("falador"))
        {
            for (VerifiedLocation location : resolved.values())
            {
                if (!"falador".equals(location.getId()) &&
                    normalize(location.getName()).contains("falador"))
                {
                    resolved.remove("falador");
                    break;
                }
            }
        }
        List<VerifiedLocation> ordered = new ArrayList<>(resolved.values());
        ordered.sort(Comparator.comparingInt(location -> positions.get(location.getId())));
        return ordered;
    }

    /** Resolves full location names only, avoiding short aliases in long Wiki excerpts. */
    public List<VerifiedLocation> resolveNamedMentions(String text)
    {
        List<VerifiedLocation> resolved = new ArrayList<>();
        Map<String, Integer> positions = new LinkedHashMap<>();
        String normalized = normalize(text);
        for (VerifiedLocation location : locations.values())
        {
            int position = phraseIndex(normalized, normalize(location.getName()));
            if (position >= 0)
            {
                resolved.add(location);
                positions.put(location.getId(), position);
            }
        }
        resolved.sort(Comparator.comparingInt(location -> positions.get(location.getId())));
        return resolved;
    }

    public List<VerifiedLocation> resolveForResponse(String question, String answer,
        List<GuideMessage> previousMessages)
    {
        Map<String, VerifiedLocation> resolved = new LinkedHashMap<>();
        // A training or item answer can mention several places as supporting
        // context. Those are not necessarily the player's requested destination.
        // Only turn answer text into route actions when the user actually asked
        // for navigation; explicit place names in the question remain eligible.
        if (isNavigationIntent(question) || isSlayerTaskIntent(question))
        {
            addAll(resolved, resolveMentions(answer));
        }
        addAll(resolved, resolveMentions(question));

        String q = normalize(question);
        if (containsAny(q, "hair", "haircut", "hairstyle", "beard", "facial hair"))
        {
            put(resolved, "falador-hairdresser");
            resolved.remove("falador");
        }
        if (containsAny(q, "skin colour", "skin color", "body type", "gender", "pronoun"))
        {
            put(resolved, "makeover-mage");
        }
        if (containsAny(q, "clothes", "clothing", "outfit", "shirt", "trousers"))
        {
            put(resolved, "thessalia");
        }

        if (containsAny(q, "there", "that place", "that npc", "get there"))
        {
            for (int i = previousMessages.size() - 1; i >= 0; i--)
            {
                List<VerifiedLocation> prior = resolveMentions(previousMessages.get(i).getText());
                if (!prior.isEmpty())
                {
                    resolved.clear();
                    addAll(resolved, prior);
                    break;
                }
            }
        }
        return new ArrayList<>(resolved.values());
    }

    private static boolean isNavigationIntent(String question)
    {
        String q = normalize(question);
        return containsAny(q,
            "get to", "go to", "travel to", "route to", "directions to",
            "walk to", "run to", "teleport to", "reach ", "where is",
            "where s", "show on map", "mark on map", "map location",
            "fastest way to", "quickest way to", "shortest way to");
    }

    private static boolean isSlayerTaskIntent(String question)
    {
        String q = normalize(question);
        return containsAny(q, "slayer task", "slayer assignment", "my task",
            "my new task", "my latest task", "new task", "latest task",
            "my assignment", "new assignment", "current task", "finish my task",
            "do my task", "task i just got", "assignment i just got");
    }

    public String asGroundingText()
    {
        StringBuilder result = new StringBuilder();
        for (VerifiedLocation location : locations.values())
        {
            result.append("- ").append(location.getName()).append(": ")
                .append(location.getGuidance()).append(" Source: ")
                .append(location.getSourceUrl()).append('\n');
        }
        return result.toString();
    }

    private void put(Map<String, VerifiedLocation> target, String id)
    {
        VerifiedLocation location = locations.get(id);
        if (location != null)
        {
            target.put(id, location);
        }
    }

    private static void addAll(Map<String, VerifiedLocation> target, List<VerifiedLocation> values)
    {
        for (VerifiedLocation value : values)
        {
            target.put(value.getId(), value);
        }
    }

    private static boolean containsAny(String text, String... phrases)
    {
        return Arrays.stream(phrases).anyMatch(phrase -> containsPhrase(text, normalize(phrase)));
    }

    private static boolean containsPhrase(String text, String phrase)
    {
        return phraseIndex(text, phrase) >= 0;
    }

    private static int phraseIndex(String text, String phrase)
    {
        java.util.regex.Matcher matcher =
            Pattern.compile("(^|[^a-z0-9])" + Pattern.quote(phrase) + "([^a-z0-9]|$)")
                .matcher(text);
        if (matcher.find())
        {
            return matcher.start() + matcher.group(1).length();
        }
        return -1;
    }

    private static String normalize(String text)
    {
        return text == null ? "" : text.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'')
            .replaceAll("\\s+", " ")
            .trim();
    }
}
