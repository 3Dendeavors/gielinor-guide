package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class GuideService
{
    private static final String BASE_INSTRUCTIONS =
        "You are Gielinor Guide, a concise in-game Old School RuneScape guide. " +
        "Answer the player's question directly in the first sentence. Then add only closely related guidance a new player is likely to need. " +
        "Prefer the supplied OSRS Wiki excerpts and verified catalog over memory. Never invent coordinates, NPC locations, item facts, costs, requirements, or quest steps. " +
        "If the sources do not establish a specific fact, say that you could not verify it. " +
        "Mention useful requirements, current costs, alternatives, and nearby services when the supplied sources establish them. " +
        "Keep the whole answer short and readable while playing. Use plain text and short bullets; do not use Markdown tables. " +
        "When discussing a verified destination, name it exactly so the local plugin can offer a trusted map marker. " +
        "For travel questions, recommend the first verified travel option the supplied player context establishes the player can use. If eligibility or ownership is unknown, phrase the recommendation conditionally and give the next verified alternative. " +
        "When a bank snapshot is available, actively search its exact item names for every teleport in the verified Wiki travel guidance. Prefer an owned direct teleport, then an owned teleport with the shortest remaining walk, before recommending a route from the current position. Shortest Path cannot inspect the bank, so do not delegate bank-item selection to it. " +
        "Give a short teleport-then-walk route. Never say an item is in the player's inventory unless the supplied context lists it. Never call a route fastest unless the supplied facts establish that comparison. " +
        "The RuneLite panel adds a Route button only when the plugin independently resolves a verified destination. Do not mention a Route or Show on map button unless the verified travel section names a resolved destination; call the actual button Route. " +
        "When the question asks about the player's levels, bank, inventory, or gear, use the supplied player context and clearly distinguish available, empty, and unavailable data. A bank marked unavailable has not been scanned and must never be treated as empty. " +
        "Do not mention unavailable player-context categories when they are irrelevant to the question. " +
        "For skill-training questions, use the player's exact current real level, recommend what to do now, and give the next useful unlock or method. Do not substitute a future method that the player cannot use yet. " +
        "For item-acquisition questions, lead with the simplest verified way to obtain the item, distinguish buying it from obtaining it yourself, and list verified requirements or component sources when supplied. " +
        "When the player states a goal such as make, build, craft, unlock, or obtain a complete set, give one ordered plan in the first answer: prerequisites, every immediate component, how each component is obtained, totals across the whole goal, the player's missing levels or items, and a verified alternative where available. Do not make the player ask separately for each ingredient. " +
        "Never infer that a crafted output can be bought merely because an ingredient is tradeable. Only offer a Grand Exchange purchase when the supplied source establishes that the specific item is tradeable. " +
        "For purpose questions such as what is this for or why should I keep it, explain the practical decision in the first answer: every important named use, the relevant items or activities, the benefit or effect, how it is activated or charged, consumption and loss risks, and whether the player's owned amount is useful. Do not replace the item's purpose with generic warnings about the location where it is used. " +
        "For best, easiest, fastest, or cheapest comparisons, state the comparison criterion before choosing a winner. Give the verified winner first, explain its exact requirements, cost, time, and randomness, then give one or two meaningful alternatives. Distinguish guaranteed rewards from random drops and distinguish ordinary follower pets from Collection Log pets. If the category has no universal winner, say so, but still answer the most natural interpretation using the supplied evidence. " +
        "For quest readiness questions, list every verified skill and prerequisite quest before any walkthrough step. Compare them with the player's real levels and completed quests when supplied, clearly identify each blocker, and do not tell the player to start the quest while a verified requirement is unmet. " +
        "For an active Slayer assignment, lead with the remaining count and any assigned-area restriction. Then give two clearly labelled choices when the sources support them: fastest practical completion and safest or lowest-attention completion. State the recommended monster variant and location, combat style, enemy attack style or elemental weakness, protection prayer, every mandatory protective item such as a nose peg or earmuffs, useful consumables, and meaningful alternatives. Konar and Wilderness assigned areas must never be ignored. Use exact equipment from the player's bank, inventory, or equipment only when those items are supplied; otherwise recommend a general melee, ranged, or magic setup without pretending the player owns it. " +
        "Resolve words such as those, them, the pieces, and each one from recent conversation. When prior verified Wiki excerpts are supplied for a follow-up, keep using that evidence instead of searching for the pronoun literally. " +
        "For appearance questions, proactively mention these traditional services when relevant: skin colour/body type at the Makeover Mage south-west of Falador; clothing at Thessalia's Fine Clothes in Varrock; hair/beard at the Falador Hairdresser north of the western bank. " +
        "Never claim that you placed a marker or can move the player. This plugin is informational only.";

    private final WikiClient wikiClient;
    private final OpenAiClient openAiClient;
    private final ConversationState conversation;
    private final LocationResolver locationResolver;
    private final TravelResolver travelResolver;
    private final SessionGroundingState sessionGrounding = new SessionGroundingState();

    public GuideService(WikiClient wikiClient, OpenAiClient openAiClient,
        ConversationState conversation, LocationResolver locationResolver,
        TravelResolver travelResolver)
    {
        this.wikiClient = wikiClient;
        this.openAiClient = openAiClient;
        this.conversation = conversation;
        this.locationResolver = locationResolver;
        this.travelResolver = travelResolver;
    }

    public void ask(String question, String playerContext, String apiKey, String model,
        Consumer<GuideResponse> onSuccess, Consumer<GuideApiException> onError)
    {
        ask(question, playerContext, apiKey, model, Collections.emptyList(), onSuccess, onError);
    }

    public void ask(String question, String playerContext, String apiKey, String model,
        List<VerifiedLocation> suppliedDestinations,
        Consumer<GuideResponse> onSuccess, Consumer<GuideApiException> onError)
    {
        ask(question, playerContext, apiKey, model, suppliedDestinations, null,
            onSuccess, onError);
    }

    public void ask(String question, String playerContext, String apiKey, String model,
        List<VerifiedLocation> suppliedDestinations, String wikiQueryOverride,
        Consumer<GuideResponse> onSuccess, Consumer<GuideApiException> onError)
    {
        List<GuideMessage> history = conversation.snapshot();
        List<VerifiedLocation> contextDestinations = mergeDestinations(suppliedDestinations,
            locationResolver.resolveForResponse(question, "", history));
        Consumer<WikiResult> continueWithGrounding = wikiResult ->
        {
            sessionGrounding.remember(wikiResult);
            String instructions = buildInstructions(wikiResult, playerContext, contextDestinations);
            openAiClient.createResponse(apiKey, model, instructions, history, answer ->
            {
                List<VerifiedLocation> destinations = mergeDestinations(contextDestinations,
                    locationResolver.resolveForResponse(question, answer, history));
                List<WikiSource> sources = mergeSources(
                    wikiResult.getSources(), destinations, travelResolver);
                onSuccess.accept(new GuideResponse(answer, sources, destinations));
            }, onError);
        };
        WikiResult carriedGrounding = sessionGrounding.forFollowUp(question);
        if (carriedGrounding != null)
        {
            continueWithGrounding.accept(carriedGrounding);
        }
        else
        {
            String wikiQuery = wikiQueryOverride == null || wikiQueryOverride.trim().isEmpty()
                ? buildWikiSearchQuery(question, contextDestinations)
                : wikiQueryOverride.trim();
            boolean comparison = WikiQueryPlanner.isComparisonQuestion(question);
            boolean hasComparisonCandidates =
                !WikiComparisonExpander.candidatePages(wikiQuery).isEmpty();
            // A curated comparison set already includes the useful acquisition
            // pages. Avoid the slower generic recipe crawl for category-level
            // questions such as "easiest pet to obtain".
            boolean acquisition = WikiQueryPlanner.isAcquisitionQuestion(question) &&
                !(comparison && hasComparisonCandidates);
            wikiClient.search(wikiQuery, acquisition,
                WikiQueryPlanner.isPurposeQuestion(question), comparison,
                WikiQueryPlanner.isQuestRequirementQuestion(question),
                continueWithGrounding);
        }
    }

    public void cancel()
    {
        wikiClient.cancel();
        openAiClient.cancel();
    }

    public void clearContext()
    {
        cancel();
        sessionGrounding.clear();
    }

    private String buildInstructions(WikiResult wikiResult, String playerContext,
        List<VerifiedLocation> contextDestinations)
    {
        return BASE_INSTRUCTIONS +
            "\n\nVERIFIED LOCATION CATALOG (coordinates are intentionally omitted from model-visible text):\n" +
            locationResolver.asGroundingText() +
            "\nVERIFIED DESTINATIONS RESOLVED FOR THIS QUESTION:\n" +
            destinationGrounding(contextDestinations) +
            "\nVERIFIED TRAVEL OPTIONS FOR THE RESOLVED DESTINATION:\n" +
            travelResolver.asGroundingText(contextDestinations) +
            "\nOSRS WIKI LOOKUP FOR THIS QUESTION:\n" + wikiResult.asGroundingText() +
            "\nPLAYER CONTEXT:\n" + playerContext;
    }

    private static String destinationGrounding(List<VerifiedLocation> destinations)
    {
        if (destinations.isEmpty())
        {
            return "None. Do not promise a Route button or invent a destination.";
        }
        StringBuilder text = new StringBuilder();
        for (VerifiedLocation destination : destinations)
        {
            text.append("- ").append(destination.getName()).append(": ")
                .append(destination.getGuidance()).append(" Source: ")
                .append(destination.getSourceUrl()).append('\n');
        }
        return text.toString();
    }

    private static List<VerifiedLocation> mergeDestinations(List<VerifiedLocation> first,
        List<VerifiedLocation> second)
    {
        Map<String, VerifiedLocation> merged = new LinkedHashMap<>();
        for (VerifiedLocation destination : first)
        {
            merged.put(destination.getId(), destination);
        }
        for (VerifiedLocation destination : second)
        {
            merged.put(destination.getId(), destination);
        }
        return new ArrayList<>(merged.values());
    }

    private static List<WikiSource> mergeSources(List<WikiSource> wikiSources,
        List<VerifiedLocation> destinations, TravelResolver travelResolver)
    {
        Map<String, WikiSource> sources = new LinkedHashMap<>();
        for (WikiSource source : wikiSources)
        {
            sources.put(source.getUrl(), source);
        }
        for (VerifiedLocation destination : destinations)
        {
            sources.put(destination.getSourceUrl(), new WikiSource(
                destination.getName(), destination.getSourceUrl(), destination.getGuidance()));
            for (VerifiedTravelOption option : travelResolver.forDestination(destination.getId()))
            {
                sources.put(option.getSourceUrl(), new WikiSource(
                    option.getName(), option.getSourceUrl(), option.getGuidance()));
            }
        }
        return new ArrayList<>(sources.values());
    }

    static String buildWikiSearchQuery(String question, List<VerifiedLocation> destinations)
    {
        String plannedQuery = WikiQueryPlanner.plan(question);
        if (destinations.isEmpty())
        {
            return plannedQuery;
        }
        StringBuilder query = new StringBuilder(plannedQuery);
        String normalizedPlanned = plannedQuery.toLowerCase(java.util.Locale.ENGLISH)
            .replaceAll("[^a-z0-9]+", " ").trim();
        for (VerifiedLocation destination : destinations)
        {
            String normalizedDestination = destination.getName()
                .toLowerCase(java.util.Locale.ENGLISH)
                .replaceAll("[^a-z0-9]+", " ").trim();
            if (!(" " + normalizedPlanned + " ").contains(" " + normalizedDestination + " "))
            {
                query.append(' ').append(destination.getName());
            }
        }
        return query.toString();
    }
}
