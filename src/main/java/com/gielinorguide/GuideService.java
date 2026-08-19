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
        "For skill-training questions, use the player's exact current real level and identify the requested criterion: fastest experience, cheapest, profitable, low-attention, or a practical experience-to-cost balance. If 'best' is ambiguous, state the criterion used. Recommend the best verified method available now, then check the supplied guide for the next materially better method or unlock within nearby levels. Quantify the level gap and every supplied requirement, explain why the next method is better, and warn the player not to overstock current-method supplies when a switch is close. Estimate a buy quantity only when the supplied method data and shared current experience support it; otherwise recommend a small batch rather than inventing a number. Do not substitute a future method that the player cannot use yet. " +
        "For item-acquisition questions, lead with the simplest verified way to obtain the item, distinguish buying it from obtaining it yourself, and list verified requirements or component sources when supplied. " +
        "For charging or recharging questions, state the exact verified materials per charge, the capacity and full-charge totals when supplied, and compare those materials with the shared bank without guessing that an unlisted item is absent when the bank is unavailable. " +
        "When the player states a goal such as make, build, craft, unlock, or obtain a complete set, give one ordered plan in the first answer: prerequisites, every immediate component, how each component is obtained, totals across the whole goal, the player's missing levels or items, and a verified alternative where available. Do not make the player ask separately for each ingredient. " +
        "Never infer that a crafted output can be bought merely because an ingredient is tradeable. Only offer a Grand Exchange purchase when the supplied source establishes that the specific item is tradeable. " +
        "For purpose questions such as what is this for or why should I keep it, explain the practical decision in the first answer: every important named use, the relevant items or activities, the benefit or effect, how it is activated or charged, consumption and loss risks, and whether the player's owned amount is useful. Do not replace the item's purpose with generic warnings about the location where it is used. " +
        "For best, easiest, fastest, or cheapest comparisons, state the comparison criterion before choosing a winner. Give the verified winner first, explain its exact requirements, cost, time, and randomness, then give one or two meaningful alternatives. Distinguish guaranteed rewards from random drops and distinguish ordinary follower pets from Collection Log pets. If the category has no universal winner, say so, but still answer the most natural interpretation using the supplied evidence. " +
        "For quest readiness questions, list every verified skill and prerequisite quest before any walkthrough step. Compare them with the player's real levels and completed quests when supplied, clearly identify each blocker, and do not tell the player to start the quest while a verified requirement is unmet. Do not rank which missing skill to train first merely by comparing level gaps; use supplied training evidence or say the available requirement evidence cannot establish the faster or better choice. " +
        "For a quest guide or walkthrough, first give a compact outline of the whole quest, then focus on the current actionable step. If requirements are unmet, replace the start step with a dependency-safe preparation plan: finish prerequisite quests only after their own verified blockers, place required skill training before the first quest that needs it, and prefer already-eligible progress. Call the plan optimal only when the supplied evidence establishes optimality. Explain optional items or actions as optional and what they change; do not assume the player knows why they were mentioned. When RuneLite quest-integration context is supplied, follow its handoff exactly and never claim a specific Quest Helper was selected or a route was applied unless that context says it was. " +
        "For an Achievement Diary question, treat the named tier as one account goal. Give a compact numbered outline of every supplied task and its verified requirements, compare skill and quest requirements with shared player context, identify blockers before recommending an order, and then focus on the first currently actionable task. Tasks may be completed in any order, so call an order optimal only when the supplied evidence establishes it. Never infer that an individual diary task is complete from skill levels alone; Quest Helper owns live task completion and the current step when its integration context is supplied. " +
        "For Slayer questions that are not about the active assignment, identify the player's actual goal before choosing an answer. For the best Slayer master or best way to train Slayer for this player, compare every verified combat, Slayer, Sailing, quest, and access requirement with the shared player context. Name the best eligible choice for the stated goal, then name the next materially better locked choice when the player is reasonably close and quantify every remaining level or quest gap. Include Mortimer as a candidate whenever his current source is supplied; do not rely on an older Slayer Master table that omits him. Explain what the recommended next master changes—such as task selection, superior-focused tasks, experience, points, risk, or unique access—only when the sources establish it. Distinguish experience or task quality from raw points and points per hour. For farming Slayer points, distinguish the highest points per task from point boosting with quick tasks and milestone tasks; state Wilderness risk and separate streaks when the supplied sources establish them. For obtaining a Slayer helmet, give one ordered plan covering the reward unlock, Crafting requirement, every component, how to obtain the black mask, assembly, and optional imbuing only when supplied by the sources; compare against the player's shared levels and owned items, recommend the best verified point-earning path for the account, and mention a nearby master unlock only when it would materially improve that path. " +
        "For questions about preparing for a raid, boss, minigame, or other named content, perform an account-readiness audit rather than giving a generic guide. Compare every supplied hard requirement and suggested skill with the player's shared real levels and completed quests; inspect shared equipment, inventory, and bank for the specifically recommended items; separate hard blockers from worthwhile upgrades; say what is already sufficient; and finish with a short ordered preparation plan. Do not call the player ready when a verified blocker is unmet, and do not invent a mandatory gear requirement from a suggested setup. If some player-context category was not shared, say which readiness check remains unknown without calling it empty. " +
        "For an active Slayer assignment, lead with the remaining count and any assigned-area restriction. Give the fastest practical recommendation first. Give a separately labelled safer or lower-attention choice only when it uses a materially different location, safespot, prayer plan, or combat method, and state exactly why it needs less input or takes less damage; eating between otherwise identical kills is not a lower-attention method. State the recommended monster variant and location, the best verified teleport or transport to that location and the remaining walk, enemy attack style and elemental weakness when supplied, protection prayer, every mandatory protective item such as a nose peg or earmuffs, useful consumables, and meaningful alternatives. Give gear advice only when the sources establish mandatory protection, a meaningful weakness, or equipment with a specific benefit for that monster; if they do not, omit gear suggestions instead of inventing a generic setup. Do not imply that a powered staff such as a trident exploits an elemental weakness unless the source establishes that it does. Konar and Wilderness assigned areas must never be ignored. Mention exact equipment and transport items from the player's bank, inventory, or equipment only when relevant evidence supports them, and phrase transport options conditionally without pretending the player owns them. Never substitute one teleport item for another: in particular, a ring of dueling is not a Slayer ring and must not be presented as a route to Slayer Tower or Stronghold Slayer Cave. If no verified transport item is present in the shared context, prefer the plugin's verified Shortest Path route from the current position over telling the player to use an unowned teleport. " +
        "For routes through caves, towers, or dungeons, distinguish protection needed while travelling from protection needed at the target; list every supplied mandatory item for hazards on the chosen route and explain any gear swap when one equipped item does not cover all of them. " +
        "Resolve words such as those, them, the pieces, and each one from recent conversation. When prior verified Wiki excerpts are supplied for a follow-up, keep using that evidence instead of searching for the pronoun literally. " +
        "For appearance questions, proactively mention these traditional services when relevant: skin colour/body type at the Makeover Mage south-west of Falador; clothing at Thessalia's Fine Clothes in Varrock; hair/beard at the Falador Hairdresser north of the western bank. " +
        "Never claim that you placed a marker or can move the player. This plugin is informational only.";

    private final WikiClient wikiClient;
    private final OpenAiClient openAiClient;
    private final ConversationState conversation;
    private final LocationResolver locationResolver;
    private final TravelResolver travelResolver;
    private final SlayerAnswerGuard slayerAnswerGuard;
    private final TripleEatAdvisor tripleEatAdvisor = new TripleEatAdvisor();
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
        this.slayerAnswerGuard = new SlayerAnswerGuard(locationResolver, travelResolver);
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
            boolean slayerLookup = wikiQueryOverride != null &&
                wikiQueryOverride.toLowerCase(java.util.Locale.ENGLISH)
                    .startsWith("slayer task/");
            List<VerifiedLocation> groundedDestinations = slayerLookup
                ? mergeDestinations(contextDestinations,
                    mergeDestinations(
                        locationResolver.resolveMentions(wikiResult.asGroundingText()),
                        wikiResult.getDestinations()))
                : contextDestinations;
            String instructions = buildInstructions(
                wikiResult, playerContext, groundedDestinations);
            boolean enforceEvidence = GroundedResponsePolicy.shouldEnforce(question,
                wikiQueryOverride) && !tripleEatAdvisor.supports(question);
            EvidenceCatalog evidenceCatalog = EvidenceCatalog.create(wikiResult,
                playerContext, groundedDestinations, travelResolver);
            if (enforceEvidence)
            {
                instructions += groundedOutputInstructions(evidenceCatalog);
            }
            Consumer<String> acceptAnswer = answer ->
            {
                String finalAnswer = answer;
                List<VerifiedLocation> forcedDestinations = Collections.emptyList();
                if (tripleEatAdvisor.supports(question))
                {
                    finalAnswer = tripleEatAdvisor.answer(playerContext);
                }
                else if (slayerLookup)
                {
                    SlayerAnswerGuard.Result guarded = slayerAnswerGuard.enforce(
                        answer, playerContext, wikiResult, groundedDestinations);
                    finalAnswer = guarded.getAnswer();
                    forcedDestinations = guarded.getDestinations();
                }
                List<VerifiedLocation> destinations = mergeDestinations(
                    mergeDestinations(contextDestinations,
                        locationResolver.resolveForResponse(question, finalAnswer, history)),
                    forcedDestinations);
                List<WikiSource> sources = mergeSources(
                    wikiResult.getSources(), destinations, travelResolver);
                onSuccess.accept(new GuideResponse(finalAnswer, sources, destinations));
            };
            if (enforceEvidence)
            {
                openAiClient.createGroundedResponse(apiKey, model, instructions, history,
                    evidenceCatalog, acceptAnswer, onError);
            }
            else
            {
                openAiClient.createResponse(apiKey, model, instructions, history,
                    acceptAnswer, onError);
            }
        };
        boolean hasExplicitWikiTarget = wikiQueryOverride != null &&
            !wikiQueryOverride.trim().isEmpty();
        WikiResult carriedGrounding = sessionGrounding.forFollowUp(
            question, hasExplicitWikiTarget);
        if (carriedGrounding != null)
        {
            continueWithGrounding.accept(carriedGrounding);
        }
        else
        {
            String wikiQuery = wikiQueryOverride == null || wikiQueryOverride.trim().isEmpty()
                ? buildWikiSearchQuery(question, contextDestinations)
                : wikiQueryOverride.trim();
            Runnable deterministicSearch = () -> searchWiki(question, wikiQuery, null,
                continueWithGrounding);
            if ((wikiQueryOverride == null || wikiQueryOverride.trim().isEmpty()) &&
                WikiQueryPlanner.needsSemanticPlanning(question, wikiQuery))
            {
                openAiClient.createWikiQueryPlan(apiKey, model, history,
                    plan ->
                    {
                        if (WikiQueryPlanner.isSemanticQuerySupportedByQuestion(
                            question, plan.getQuery()))
                        {
                            searchWiki(question, plan.getQuery(), plan.getIntent(),
                                continueWithGrounding);
                        }
                        else
                        {
                            deterministicSearch.run();
                        }
                    },
                    deterministicSearch);
            }
            else
            {
                deterministicSearch.run();
            }
        }
    }

    private void searchWiki(String question, String wikiQuery,
        SemanticWikiQuery.Intent semanticIntent, Consumer<WikiResult> callback)
    {
        boolean slayerProgression = WikiQueryPlanner.isSlayerProgressionQuery(wikiQuery);
        boolean comparison = WikiQueryPlanner.isComparisonQuestion(question) ||
            semanticIntent == SemanticWikiQuery.Intent.COMPARISON || slayerProgression;
        boolean hasComparisonCandidates =
            !WikiComparisonExpander.candidatePages(wikiQuery).isEmpty();
        boolean charging = WikiQueryPlanner.isChargingQuestion(question);
        boolean acquisition = !charging && (WikiQueryPlanner.isAcquisitionQuestion(question) ||
            semanticIntent == SemanticWikiQuery.Intent.ACQUISITION) &&
            ("Slayer helmet".equals(wikiQuery) ||
                !(comparison && hasComparisonCandidates));
        boolean purpose = charging || WikiQueryPlanner.isPurposeQuestion(question) ||
            semanticIntent == SemanticWikiQuery.Intent.PURPOSE;
        boolean questGuidance = WikiQueryPlanner.isQuestRequirementQuestion(question) ||
            WikiQueryPlanner.isQuestWalkthroughQuestion(question, wikiQuery) ||
            semanticIntent == SemanticWikiQuery.Intent.QUEST;
        wikiClient.search(wikiQuery, acquisition, purpose, comparison,
            questGuidance, callback);
    }

    private static String groundedOutputInstructions(EvidenceCatalog evidenceCatalog)
    {
        return "\n\nSTRICT EVIDENCE OUTPUT:\n" +
            "Return each sentence or bullet as one statements[] item. For every factual or " +
            "actionable statement, cite one to three evidence entries and copy a short exact " +
            "quote from each cited entry. Never cite an entry that does not directly support " +
            "the statement. An ordered sequence must have a quote that establishes the same " +
            "order; a list of items alone is not evidence of their order. If the evidence does " +
            "not establish the answer, return one statement beginning 'I couldn't verify' with " +
            "an empty evidence array. The player will see the statement text, not the citations.\n" +
            "EVIDENCE ENTRIES:\n" + evidenceCatalog.asPromptText();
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
