package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class LocalTravelAdvisor
{
    private static final int GRAND_EXCHANGE_RADIUS_TILES = 40;
    private static final Pattern CHARGED_RING_OF_WEALTH =
        Pattern.compile("^ring of wealth (?:\\([1-5]\\)|\\(i[1-5]\\))$");
    private static final Pattern UNCHARGED_RING_OF_WEALTH =
        Pattern.compile("^ring of wealth(?: \\(i\\))?$");
    private static final Pattern CHARGED_SKILLS_NECKLACE =
        Pattern.compile("^skills necklace ?\\([1-6]\\)$");
    private final LocationResolver locationResolver;

    public LocalTravelAdvisor(LocationResolver locationResolver)
    {
        this.locationResolver = locationResolver;
    }

    public boolean supports(String question, List<GuideMessage> history)
    {
        String normalized = normalize(question);
        boolean travelQuestion = normalized.contains("get to") || normalized.contains("get 2") ||
            normalized.contains("go to") || normalized.contains("go 2") ||
            normalized.contains("travel to") || normalized.contains("fastest") ||
            normalized.contains("quickest") || normalized.contains("shortest route") ||
            normalized.contains("best way") || normalized.contains("best route") ||
            normalized.contains("route to") || normalized.contains("directions") ||
            normalized.contains("navigate") || normalized.contains("way to") ||
            normalized.contains("path to") || normalized.contains("how do i reach") ||
            normalized.contains("how can i get") || normalized.contains("how can i reach") ||
            normalized.contains("take me") || normalized.contains("teleport to") ||
            normalized.startsWith("tp ") || normalized.startsWith("tele ") ||
            normalized.startsWith("where is") || normalized.startsWith("wheres");
        if (!travelQuestion)
        {
            return false;
        }
        if (mentionsGrandExchange(normalized) || mentionsFalador(normalized))
        {
            return true;
        }
        if (normalized.contains("get there") || normalized.contains("go there"))
        {
            for (int i = history.size() - 1; i >= 0; i--)
            {
                String prior = normalize(history.get(i).getText());
                if (mentionsGrandExchange(prior) || mentionsFalador(prior))
                {
                    return true;
                }
            }
        }
        return false;
    }

    public GuideResponse answer(TravelContext context)
    {
        VerifiedLocation destination = locationResolver.byId("grand-exchange");
        if (destination != null && context.getCurrentLocation() != null &&
            context.getCurrentLocation().distanceTo2D(destination.getWorldPoint()) <=
                GRAND_EXCHANGE_RADIUS_TILES)
        {
            return new GuideResponse(
                "You are already at the Grand Exchange, so no teleport or route is needed.",
                Collections.singletonList(new WikiSource("Grand Exchange - OSRS Wiki",
                    destination.getSourceUrl(), destination.getGuidance())),
                Collections.emptyList());
        }

        int ringEquipment = context.equipmentQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches());
        int ringInventory = context.inventoryQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches());
        int ringBank = context.bankQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches());
        int necklaceEquipment = context.equipmentQuantity(name -> CHARGED_SKILLS_NECKLACE.matcher(name).matches());
        int necklaceInventory = context.inventoryQuantity(name -> CHARGED_SKILLS_NECKLACE.matcher(name).matches());
        int necklaceBank = context.bankQuantity(name -> CHARGED_SKILLS_NECKLACE.matcher(name).matches());
        int tabletInventory = context.inventoryQuantity(name -> name.equals("varrock teleport"));
        int tabletBank = context.bankQuantity(name -> name.equals("varrock teleport"));

        String answer;
        String routeSource;
        String routeTitle;
        GuideResponse.Routing routing;
        if (ringEquipment > 0)
        {
            answer = "Use the charged ring of wealth you are wearing: right-click it and choose Grand Exchange. " +
                "It teleports directly to the entrance. Gielinor Guide chose the teleport; Shortest Path now has the verified destination.";
            routeTitle = "Ring of wealth";
            routeSource = "https://oldschool.runescape.wiki/w/Ring_of_wealth";
            routing = GuideResponse.Routing.ROUTE_NOW;
        }
        else if (ringInventory > 0)
        {
            answer = "Use the charged ring of wealth in your inventory: rub it and choose Grand Exchange. " +
                "It teleports directly to the entrance. Gielinor Guide chose the teleport; Shortest Path now has the verified destination.";
            routeTitle = "Ring of wealth";
            routeSource = "https://oldschool.runescape.wiki/w/Ring_of_wealth";
            routing = GuideResponse.Routing.ROUTE_NOW;
        }
        else if (ringBank > 0)
        {
            answer = "Grab a charged ring of wealth from your bank (" + ringBank +
                " available), rub it, and choose Grand Exchange. It teleports directly to the entrance. " +
                "Gielinor Guide chose the bank item. Once it appears in your inventory or equipment, " +
                "I'll send the verified destination to Shortest Path.";
            routeTitle = "Ring of wealth";
            routeSource = "https://oldschool.runescape.wiki/w/Ring_of_wealth";
            routing = GuideResponse.Routing.AFTER_PREPARATION;
        }
        else if (necklaceEquipment > 0 || necklaceInventory > 0 || necklaceBank > 0)
        {
            int available = necklaceEquipment + necklaceInventory + necklaceBank;
            answer = "No charged ring of wealth was found. " +
                (necklaceEquipment > 0 || necklaceInventory > 0 ? "Use" : "Grab") + " a charged skills necklace" +
                (necklaceEquipment > 0 ? " you are wearing" : necklaceInventory > 0
                    ? " from your inventory" : " from your bank (" + available + " available)") +
                ", teleport to the Cooking Guild, then run north to the Grand Exchange. " +
                (necklaceEquipment > 0 || necklaceInventory > 0
                    ? "I set the verified destination for Shortest Path."
                    : "Once you withdraw it, I'll send the verified destination to Shortest Path.");
            routeTitle = "Skills necklace";
            routeSource = "https://oldschool.runescape.wiki/w/Skills_necklace";
            routing = necklaceEquipment > 0 || necklaceInventory > 0
                ? GuideResponse.Routing.ROUTE_NOW
                : GuideResponse.Routing.AFTER_PREPARATION;
        }
        else if (tabletInventory > 0 || tabletBank > 0)
        {
            int available = tabletInventory + tabletBank;
            answer = "No charged ring of wealth or skills necklace was found. " +
                (tabletInventory > 0 ? "Break" : "Grab") + " a Varrock teleport" +
                (tabletInventory > 0 ? " from your inventory" : " from your bank (" + available + " available)") +
                ", then walk north-west from Varrock Square. If your Medium Varrock Diary teleport is configured, it can land at the Grand Exchange instead. " +
                (tabletInventory > 0
                    ? "I set the verified destination for Shortest Path."
                    : "Once you withdraw it, I'll send the verified destination to Shortest Path.");
            routeTitle = "Varrock teleport";
            routeSource = "https://oldschool.runescape.wiki/w/Varrock_teleport_(tablet)";
            routing = tabletInventory > 0
                ? GuideResponse.Routing.ROUTE_NOW
                : GuideResponse.Routing.AFTER_PREPARATION;
        }
        else if (canCastVarrockTeleport(context))
        {
            answer = "No verified teleport item was found. Grab 3 air runes, 1 fire rune, and 1 law rune, " +
                "use the standard spellbook to cast Varrock Teleport, then walk north-west. " +
                "If your Medium Varrock Diary teleport is configured, it can land at the Grand Exchange instead. " +
                (canCastVarrockTeleportNow(context)
                    ? "I set the verified destination for Shortest Path."
                    : "Once the runes are in your inventory, I'll send the verified destination to Shortest Path.");
            routeTitle = "Varrock Teleport";
            routeSource = "https://oldschool.runescape.wiki/w/Varrock_Teleport";
            routing = canCastVarrockTeleportNow(context)
                ? GuideResponse.Routing.ROUTE_NOW
                : GuideResponse.Routing.AFTER_PREPARATION;
        }
        else
        {
            boolean unchargedRing = context.totalQuantity(name -> UNCHARGED_RING_OF_WEALTH.matcher(name).matches()) > 0;
            if (!context.isBankSnapshotAvailable())
            {
                answer = "I have not scanned your bank in this plugin session, so I cannot rank your bank teleports yet. " +
                    "Shortest Path cannot inspect it for me. Open your bank once, wait for the bank-ready status, then ask again. " +
                    "I will not assume that an unavailable bank means you own nothing. " +
                    "I have not started Shortest Path because the bank state is unknown.";
            }
            else
            {
                answer = "I checked your inventory, equipment, and bank but could not find a verified fast teleport you can currently use, " +
                    "so the safe fallback is to walk to the Grand Exchange north-west of Varrock. " +
                    (unchargedRing ? "Your uncharged ring of wealth cannot teleport until it is charged at the Fountain of Rune. " : "") +
                    "I set the verified destination for Shortest Path.";
            }
            routeTitle = "Grand Exchange transportation";
            routeSource = "https://oldschool.runescape.wiki/w/Grand_Exchange#Transportation";
            routing = context.isBankSnapshotAvailable()
                ? GuideResponse.Routing.ROUTE_NOW
                : GuideResponse.Routing.NONE;
        }

        List<WikiSource> sources = new ArrayList<>();
        sources.add(new WikiSource(routeTitle, routeSource, "Verified travel option."));
        sources.add(new WikiSource("Grand Exchange - OSRS Wiki",
            "https://oldschool.runescape.wiki/w/Grand_Exchange", "Verified destination and transportation list."));
        return new GuideResponse(answer, sources, destination == null
            ? Collections.emptyList() : Collections.singletonList(destination), routing);
    }

    public GuideResponse answer(String question, List<GuideMessage> history, TravelContext context)
    {
        String normalized = normalize(question);
        if (mentionsFalador(normalized))
        {
            return answerFalador(context);
        }
        if ((normalized.contains("get there") || normalized.contains("go there")) &&
            !mentionsGrandExchange(normalized))
        {
            for (int i = history.size() - 1; i >= 0; i--)
            {
                String prior = normalize(history.get(i).getText());
                if (mentionsFalador(prior))
                {
                    return answerFalador(context);
                }
                if (mentionsGrandExchange(prior))
                {
                    break;
                }
            }
        }
        return answer(context);
    }

    private GuideResponse answerFalador(TravelContext context)
    {
        VerifiedLocation destination = locationResolver.byId("falador");
        if (destination != null && context.getCurrentLocation() != null &&
            context.getCurrentLocation().distanceTo2D(destination.getWorldPoint()) <=
                GRAND_EXCHANGE_RADIUS_TILES)
        {
            return new GuideResponse(
                "You are already in central Falador, so no teleport or route is needed.",
                Collections.singletonList(new WikiSource("Falador - OSRS Wiki",
                    destination.getSourceUrl(), destination.getGuidance())),
                Collections.emptyList());
        }

        int ringEquipment = context.equipmentQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches());
        int ringInventory = context.inventoryQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches());
        int ringBank = context.bankQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches());
        int tabletInventory = context.inventoryQuantity(name -> name.equals("falador teleport"));
        int tabletBank = context.bankQuantity(name -> name.equals("falador teleport"));

        String answer;
        String routeTitle;
        String routeSource;
        GuideResponse.Routing routing;
        if (ringEquipment > 0 || ringInventory > 0 || ringBank > 0)
        {
            int available = ringEquipment + ringInventory + ringBank;
            boolean carried = ringEquipment > 0 || ringInventory > 0;
            answer = (carried ? "Use" : "Grab") + " a charged ring of wealth" +
                (ringEquipment > 0 ? " you are wearing" : ringInventory > 0
                    ? " from your inventory" : " from your bank (" + available + " available)") +
                " and choose Falador Park. That is a direct verified teleport into Falador. " +
                (carried ? "I sent central Falador to Shortest Path."
                    : "Once you withdraw it, I'll send central Falador to Shortest Path.");
            routeTitle = "Ring of wealth";
            routeSource = "https://oldschool.runescape.wiki/w/Ring_of_wealth";
            routing = carried ? GuideResponse.Routing.ROUTE_NOW : GuideResponse.Routing.AFTER_PREPARATION;
        }
        else if (tabletInventory > 0 || tabletBank > 0)
        {
            boolean carried = tabletInventory > 0;
            int available = tabletInventory + tabletBank;
            answer = (carried ? "Break" : "Grab") + " a Falador teleport tablet" +
                (carried ? " from your inventory" : " from your bank (" + available + " available)") +
                ". It teleports to central Falador. " +
                (carried ? "I sent the verified destination to Shortest Path."
                    : "Once you withdraw it, I'll send the verified destination to Shortest Path.");
            routeTitle = "Falador teleport (tablet)";
            routeSource = "https://oldschool.runescape.wiki/w/Falador_teleport_(tablet)";
            routing = carried ? GuideResponse.Routing.ROUTE_NOW : GuideResponse.Routing.AFTER_PREPARATION;
        }
        else if (canCastFaladorTeleport(context))
        {
            boolean carried = canCastFaladorTeleportNow(context);
            answer = "Use Falador Teleport on the standard spellbook: it requires 37 Magic, 3 air runes, " +
                "1 water rune, and 1 law rune. " +
                (carried ? "I sent central Falador to Shortest Path."
                    : "Once the runes are in your inventory, I'll send central Falador to Shortest Path.");
            routeTitle = "Falador Teleport";
            routeSource = "https://oldschool.runescape.wiki/w/Falador_Teleport";
            routing = carried ? GuideResponse.Routing.ROUTE_NOW : GuideResponse.Routing.AFTER_PREPARATION;
        }
        else
        {
            answer = context.isBankSnapshotAvailable()
                ? "I checked your carried items and bank but did not find a verified direct Falador teleport. " +
                    "I sent central Falador to Shortest Path so it can calculate the best currently usable route."
                : "I have not scanned your bank this session, so I cannot rank bank teleports. " +
                    "Open your bank once and ask again; I will not assume an unavailable bank is empty.";
            routeTitle = "Falador transportation";
            routeSource = "https://oldschool.runescape.wiki/w/Falador#Transportation";
            routing = context.isBankSnapshotAvailable()
                ? GuideResponse.Routing.ROUTE_NOW : GuideResponse.Routing.NONE;
        }

        List<WikiSource> sources = new ArrayList<>();
        sources.add(new WikiSource(routeTitle, routeSource, "Verified travel option."));
        sources.add(new WikiSource("Falador - OSRS Wiki", destination.getSourceUrl(), destination.getGuidance()));
        return new GuideResponse(answer, sources, destination == null
            ? Collections.emptyList() : Collections.singletonList(destination), routing);
    }

    boolean hasPreparedTeleport(TravelContext context)
    {
        return context.carriedQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches()) > 0 ||
            context.carriedQuantity(name -> CHARGED_SKILLS_NECKLACE.matcher(name).matches()) > 0 ||
            context.inventoryQuantity(name -> name.equals("varrock teleport")) > 0 ||
            canCastVarrockTeleportNow(context);
    }

    boolean hasPreparedTeleport(VerifiedLocation destination, TravelContext context)
    {
        if (destination != null && "falador".equals(destination.getId()))
        {
            return context.carriedQuantity(name -> CHARGED_RING_OF_WEALTH.matcher(name).matches()) > 0 ||
                context.inventoryQuantity(name -> name.equals("falador teleport")) > 0 ||
                canCastFaladorTeleportNow(context);
        }
        return hasPreparedTeleport(context);
    }

    private static boolean canCastVarrockTeleport(TravelContext context)
    {
        return context.getMagicLevel() >= 25 &&
            context.totalQuantity(name -> name.equals("air rune")) >= 3 &&
            context.totalQuantity(name -> name.equals("fire rune")) >= 1 &&
            context.totalQuantity(name -> name.equals("law rune")) >= 1;
    }

    private static boolean canCastVarrockTeleportNow(TravelContext context)
    {
        return context.getMagicLevel() >= 25 &&
            context.carriedQuantity(name -> name.equals("air rune")) >= 3 &&
            context.carriedQuantity(name -> name.equals("fire rune")) >= 1 &&
            context.carriedQuantity(name -> name.equals("law rune")) >= 1;
    }

    private static boolean canCastFaladorTeleport(TravelContext context)
    {
        return context.getMagicLevel() >= 37 &&
            context.totalQuantity(name -> name.equals("air rune")) >= 3 &&
            context.totalQuantity(name -> name.equals("water rune")) >= 1 &&
            context.totalQuantity(name -> name.equals("law rune")) >= 1;
    }

    private static boolean canCastFaladorTeleportNow(TravelContext context)
    {
        return context.getMagicLevel() >= 37 &&
            context.carriedQuantity(name -> name.equals("air rune")) >= 3 &&
            context.carriedQuantity(name -> name.equals("water rune")) >= 1 &&
            context.carriedQuantity(name -> name.equals("law rune")) >= 1;
    }

    private static boolean mentionsGrandExchange(String normalized)
    {
        return normalized.contains("grand exchange") ||
            Pattern.compile("(^| )(?:ge|g e|grand exch)( |$)").matcher(normalized).find();
    }

    private static boolean mentionsFalador(String normalized)
    {
        return Pattern.compile("(^| )(?:falador|fally)( |$)").matcher(normalized).find();
    }

    private static String normalize(String value)
    {
        return value.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
