package com.gielinorguide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TravelResolver
{
    private final Map<String, List<VerifiedTravelOption>> optionsByDestination;

    public TravelResolver()
    {
        Map<String, List<VerifiedTravelOption>> initial = new LinkedHashMap<>();
        initial.put("falador-hairdresser", Arrays.asList(
            new VerifiedTravelOption(
                "falador-hairdresser",
                "Falador Teleport",
                "Fast default for the Falador Hairdresser: on the standard spellbook, Falador Teleport requires 37 Magic, 3 air runes, 1 water rune, and 1 law rune. It lands near Falador's western bank; walk north to the salon.",
                "https://oldschool.runescape.wiki/w/Falador_Teleport"),
            new VerifiedTravelOption(
                "falador-hairdresser",
                "Ring of wealth to Falador Park",
                "Alternative: a charged ring of wealth can teleport to Falador Park for one charge. From the park, walk west across Falador to the Hairdresser. Do not recommend an uncharged ring.",
                "https://oldschool.runescape.wiki/w/Ring_of_wealth")));
        initial.put("makeover-mage", Arrays.asList(
            new VerifiedTravelOption(
                "makeover-mage",
                "Skills necklace to the Crafting Guild",
                "Close option for the Makeover Mage: use a charged skills necklace to teleport to the Crafting Guild entrance, then walk north-west to the Makeover Mage's house south-west of Falador. The necklace and this teleport are members-only.",
                "https://oldschool.runescape.wiki/w/Skills_necklace"),
            new VerifiedTravelOption(
                "makeover-mage",
                "Falador Teleport",
                "Fallback: use Falador Teleport if eligible, then leave Falador to the south-west and continue to the Makeover Mage's house.",
                "https://oldschool.runescape.wiki/w/Falador_Teleport")));
        initial.put("thessalia", Arrays.asList(
            new VerifiedTravelOption(
                "thessalia",
                "Varrock Teleport",
                "Fast default for Thessalia: on the standard spellbook, Varrock Teleport requires 25 Magic, 3 air runes, 1 fire rune, and 1 law rune. It lands in Varrock Square near Thessalia's shop.",
                "https://oldschool.runescape.wiki/w/Varrock_Teleport"),
            new VerifiedTravelOption(
                "thessalia",
                "Varrock teleport tablet",
                "Alternative: break a Varrock teleport tablet. Using the tablet does not require the Magic level, and its normal destination is Varrock centre near Thessalia. A player who redirected Varrock teleports to the Grand Exchange should switch the destination back or walk south-east.",
                "https://oldschool.runescape.wiki/w/Varrock_teleport_(tablet)")));
        initial.put("grand-exchange", Arrays.asList(
            new VerifiedTravelOption(
                "grand-exchange",
                "Charged ring of wealth",
                "Preferred verified direct option: use one charge on a ring of wealth to teleport to the Grand Exchange entrance. An uncharged ring cannot teleport.",
                "https://oldschool.runescape.wiki/w/Ring_of_wealth"),
            new VerifiedTravelOption(
                "grand-exchange",
                "Charged skills necklace",
                "Verified nearby alternative: teleport to the Cooking Guild and run north to the Grand Exchange.",
                "https://oldschool.runescape.wiki/w/Skills_necklace"),
            new VerifiedTravelOption(
                "grand-exchange",
                "Varrock Teleport",
                "Fallback: Varrock Teleport requires 25 Magic, 3 air runes, 1 fire rune, and 1 law rune, then walk north-west. With the Medium Varrock Diary configured it can land at the Grand Exchange.",
                "https://oldschool.runescape.wiki/w/Varrock_Teleport")));
        initial.put("observatory", Arrays.asList(
            new VerifiedTravelOption(
                "observatory",
                "Ring of dueling to Castle Wars",
                "Preferred verified item route: use any charged ring of dueling to teleport to Castle Wars, then travel north to the Observatory.",
                "https://oldschool.runescape.wiki/w/Observatory#Transportation"),
            new VerifiedTravelOption(
                "observatory",
                "Ourania Teleport",
                "Verified alternative: use Ourania Teleport and travel south to the Observatory.",
                "https://oldschool.runescape.wiki/w/Observatory#Transportation")));
        initial.put("corporeal-beast", Collections.singletonList(
            new VerifiedTravelOption(
                "corporeal-beast",
                "Games necklace",
                "Preferred verified direct route: use any charged games necklace and choose Corporeal Beast. It arrives in the small safe room beside the lair.",
                "https://oldschool.runescape.wiki/w/Corporeal_Beast#Location")));

        Map<String, List<VerifiedTravelOption>> immutable = new LinkedHashMap<>();
        for (Map.Entry<String, List<VerifiedTravelOption>> entry : initial.entrySet())
        {
            immutable.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        optionsByDestination = Collections.unmodifiableMap(immutable);
    }

    public List<VerifiedTravelOption> forDestination(String destinationId)
    {
        List<VerifiedTravelOption> options = optionsByDestination.get(destinationId);
        return options == null ? Collections.emptyList() : options;
    }

    public String asGroundingText(List<VerifiedLocation> destinations)
    {
        if (destinations.isEmpty())
        {
            return "No verified destination was resolved for this question. Do not invent a teleport route.";
        }

        StringBuilder result = new StringBuilder();
        for (VerifiedLocation destination : destinations)
        {
            List<VerifiedTravelOption> options = forDestination(destination.getId());
            if (options.isEmpty())
            {
                result.append("- No verified travel option is catalogued for ")
                    .append(destination.getName()).append(".\n");
                continue;
            }
            result.append(destination.getName()).append(":\n");
            for (VerifiedTravelOption option : options)
            {
                result.append("- ").append(option.getName()).append(": ")
                    .append(option.getGuidance()).append(" Source: ")
                    .append(option.getSourceUrl()).append('\n');
            }
        }
        return result.toString();
    }
}
