package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Prevents an incomplete model answer from discarding verified Slayer evidence. */
final class SlayerAnswerGuard
{
    private static final Pattern CONTEXT_FIELD = Pattern.compile(
        "(?im)^-\\s*(Task|Remaining|Assigned area|Equipment):\\s*(.+)$");
    private static final Pattern EVIDENCE_FIELD = Pattern.compile(
        "(?im)^-\\s*(attack style|elemental weakness|elemental weakness bonus):\\s*(.+)$");
    private static final Pattern REQUIRED_ITEMS = Pattern.compile(
        "(?i)\\b(?:an?\\s+)?([a-z][a-z '()-]{1,35}(?:\\s+or\\s+[a-z][a-z '()-]{1,35})?)\\s+is required\\b");
    private final LocationResolver locationResolver;
    private final TravelResolver travelResolver;

    SlayerAnswerGuard(LocationResolver locationResolver, TravelResolver travelResolver)
    {
        this.locationResolver = locationResolver;
        this.travelResolver = travelResolver;
    }

    Result enforce(String answer, String playerContext, WikiResult wikiResult,
        List<VerifiedLocation> verifiedDestinations)
    {
        List<VerifiedLocation> availableDestinations =
            new ArrayList<>(verifiedDestinations);
        Facts facts = facts(playerContext, wikiResult, availableDestinations);
        applyReviewedFallback(facts, availableDestinations);
        applyAssignedAreaPreference(facts, availableDestinations);
        VerifiedLocation destination = selectDestination(facts.assignedArea,
            availableDestinations);
        List<VerifiedLocation> destinations = destination == null
            ? Collections.emptyList() : Collections.singletonList(destination);
        if (isComplete(answer, facts))
        {
            return new Result(answer, destinations, false);
        }

        return new Result(fallback(facts, destination), destinations, true);
    }

    private static boolean isComplete(String answer, Facts facts)
    {
        String normalized = normalize(answer);
        if (normalized.contains("couldn t verify") ||
            normalized.contains("could not verify") ||
            normalized.contains("won t guess") ||
            normalized.contains("will not guess"))
        {
            return false;
        }
        if (!hasActionableGuidance(normalized))
        {
            return false;
        }
        if (!facts.preferredDestinationId.isEmpty() &&
            !containsDestination(answer,
                destinationsWithId(facts.destinations, facts.preferredDestinationId)))
        {
            return false;
        }
        if (facts.preferredDestinationId.isEmpty() && !facts.destinations.isEmpty() &&
            !containsDestination(answer, facts.destinations))
        {
            return false;
        }
        if (!facts.attackStyle.isEmpty() &&
            !normalized.contains(normalize(facts.attackStyle)))
        {
            return false;
        }
        if (!facts.weakness.isEmpty() &&
            !normalized.contains(normalize(facts.weakness)))
        {
            return false;
        }
        if (!facts.requiredItems.isEmpty() &&
            !containsAny(normalized, facts.requiredItems))
        {
            return false;
        }
        return true;
    }

    private String fallback(Facts facts, VerifiedLocation destination)
    {
        StringBuilder answer = new StringBuilder();
        boolean hasGuidance = false;
        if (!facts.remaining.isEmpty() && !facts.task.isEmpty())
        {
            answer.append("You have ").append(facts.remaining).append(' ')
                .append(facts.task).append(" remaining");
            if (!facts.assignedArea.isEmpty() &&
                !facts.assignedArea.toLowerCase(Locale.ENGLISH).startsWith("none"))
            {
                answer.append(", restricted to ").append(facts.assignedArea);
            }
            answer.append(".\n\n");
        }

        if (destination != null)
        {
            hasGuidance = true;
            answer.append("- Go to: ").append(destination.getName())
                .append(". The automatic Shortest Path route ")
                .append(destination.getGuidance().contains("final objective")
                    ? "targets a verified monster spawn inside.\n"
                    : "uses this assignment location.\n");
            appendTravelOptions(answer, destination);
            if (!facts.routeInstruction.isEmpty())
            {
                answer.append("- Inside route: ").append(facts.routeInstruction).append('\n');
            }
        }
        else if (!facts.locationSentence.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Location: ").append(facts.locationSentence).append('\n');
        }
        if (!facts.riskSentence.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Risk: ").append(facts.riskSentence).append('\n');
        }
        if (!facts.accessSentence.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Access: ").append(facts.accessSentence).append('\n');
        }
        if (!facts.requiredSentence.isEmpty())
        {
            hasGuidance = true;
            String equipped = equippedRequiredItem(facts.equipment, facts.requiredItems);
            answer.append("- Protection: ");
            if (!equipped.isEmpty())
            {
                answer.append("Your ").append(equipped).append(" is already equipped. ");
            }
            answer.append(facts.requiredSentence);
            if (!facts.protectionPrayerSentence.isEmpty() &&
                !normalize(facts.requiredSentence).contains(
                    normalize(facts.protectionPrayerSentence)))
            {
                answer.append(' ').append(facts.protectionPrayerSentence);
            }
            answer.append('\n');
        }
        else if (!facts.protectionPrayerSentence.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Protection: ").append(facts.protectionPrayerSentence).append('\n');
        }

        if (!facts.attackStyle.isEmpty() || !facts.weakness.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Combat: ");
            if (!facts.attackStyle.isEmpty())
            {
                answer.append("They attack with ").append(facts.attackStyle).append(". ");
            }
            if (!facts.weakness.isEmpty())
            {
                answer.append("Elemental weakness: ").append(facts.weakness);
                if (!facts.weaknessBonus.isEmpty())
                {
                    answer.append(" (").append(facts.weaknessBonus.replace("%", ""))
                        .append("%)");
                }
                answer.append(". If using Magic, use that element’s spells rather than assuming a powered staff triggers the weakness.");
            }
            answer.append('\n');
        }
        if (!facts.combatAdviceSentence.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Combat option: ").append(facts.combatAdviceSentence).append('\n');
        }
        if (!facts.usefulSupplySentence.isEmpty())
        {
            hasGuidance = true;
            answer.append("- Useful supplies: ").append(facts.usefulSupplySentence).append('\n');
        }
        if (!hasGuidance)
        {
            answer.append("I couldn't load actionable guidance from the resolved OSRS Wiki page. " +
                "Try again; the task count alone is not a complete answer.");
        }
        return answer.toString().trim();
    }

    private void appendTravelOptions(StringBuilder answer, VerifiedLocation destination)
    {
        List<VerifiedTravelOption> options = travelResolver.forDestination(destination.getId());
        if (options.isEmpty())
        {
            return;
        }
        answer.append("- Travel: ").append(options.get(0).getGuidance());
        if (options.size() > 1)
        {
            answer.append(" Otherwise, ")
                .append(lowercaseFirst(options.get(1).getGuidance()));
        }
        answer.append('\n');
    }

    private static String lowercaseFirst(String value)
    {
        return value.isEmpty() ? value : Character.toLowerCase(value.charAt(0)) +
            value.substring(1);
    }

    private static void applyAssignedAreaPreference(Facts facts,
        List<VerifiedLocation> destinations)
    {
        String normalizedArea = normalize(facts.assignedArea);
        if (normalizedArea.isEmpty() || normalizedArea.startsWith("none"))
        {
            return;
        }
        String assignedId = "";
        for (VerifiedLocation destination : destinations)
        {
            if (matchesAssignedArea(normalizedArea, destination))
            {
                assignedId = destination.getId();
                break;
            }
        }
        if (!assignedId.isEmpty())
        {
            promoteDestination(destinations, assignedId);
            facts.preferredDestinationId = assignedId;
            facts.routeInstruction = "";
        }
    }

    private void applyReviewedFallback(Facts facts,
        List<VerifiedLocation> availableDestinations)
    {
        if (!"aberrant spectres".equals(normalize(facts.task)))
        {
            return;
        }
        if (facts.attackStyle.isEmpty())
        {
            facts.attackStyle = "Magic";
        }
        if (facts.weakness.isEmpty())
        {
            facts.weakness = "Air";
        }
        if (facts.weaknessBonus.isEmpty())
        {
            facts.weaknessBonus = "50";
        }
        if (facts.requiredItems.isEmpty())
        {
            facts.requiredItems.add("nose peg");
            facts.requiredItems.add("Slayer helmet");
        }
        if (facts.requiredSentence.isEmpty())
        {
            facts.requiredSentence =
                "A nose peg or Slayer helmet is required to prevent their stat-draining special attack.";
        }
        if (facts.protectionPrayerSentence.isEmpty())
        {
            facts.protectionPrayerSentence =
                "Use Protect from Magic against their normal attacks.";
        }
        if (facts.usefulSupplySentence.isEmpty())
        {
            facts.usefulSupplySentence =
                "Bring food and enough prayer restoration for the remaining kills; a herb sack and seed box help with their frequent drops.";
        }
        addDestinationIfMissing(availableDestinations,
            locationResolver.byId("slayer-tower"));
        addDestinationIfMissing(availableDestinations,
            locationResolver.byId("stronghold-slayer-cave"));
        promoteDestination(availableDestinations, "slayer-tower");
        facts.preferredDestinationId = "slayer-tower";
        facts.routeInstruction =
            "From Canifis, go north-west to Slayer Tower. Enter on the ground floor, then climb the 61 Agility spiked chain to the aberrant spectres on the 1st floor (UK), called the 2nd floor in US numbering.";
    }

    private static void addDestinationIfMissing(List<VerifiedLocation> destinations,
        VerifiedLocation addition)
    {
        if (addition == null)
        {
            return;
        }
        for (VerifiedLocation destination : destinations)
        {
            if (destination.getId().equals(addition.getId()))
            {
                return;
            }
        }
        destinations.add(addition);
    }

    private static void promoteDestination(List<VerifiedLocation> destinations, String id)
    {
        for (int i = 0; i < destinations.size(); i++)
        {
            if (id.equals(destinations.get(i).getId()))
            {
                VerifiedLocation preferred = destinations.remove(i);
                destinations.add(0, preferred);
                return;
            }
        }
    }

    private static List<VerifiedLocation> destinationsWithId(
        List<VerifiedLocation> destinations, String id)
    {
        for (VerifiedLocation destination : destinations)
        {
            if (id.equals(destination.getId()))
            {
                return Collections.singletonList(destination);
            }
        }
        return Collections.emptyList();
    }

    private static Facts facts(String playerContext, WikiResult wikiResult,
        List<VerifiedLocation> destinations)
    {
        Facts facts = new Facts(destinations);
        Matcher context = CONTEXT_FIELD.matcher(playerContext == null ? "" : playerContext);
        while (context.find())
        {
            String name = context.group(1).toLowerCase(Locale.ENGLISH);
            String value = context.group(2).trim();
            if ("task".equals(name))
            {
                facts.task = value;
            }
            else if ("remaining".equals(name))
            {
                facts.remaining = value;
            }
            else if ("assigned area".equals(name))
            {
                facts.assignedArea = value;
            }
            else if ("equipment".equals(name))
            {
                facts.equipment = value;
            }
        }

        String grounding = wikiResult == null ? "" : wikiResult.asGroundingText();
        Matcher evidence = EVIDENCE_FIELD.matcher(grounding);
        while (evidence.find())
        {
            String name = evidence.group(1).toLowerCase(Locale.ENGLISH);
            String value = evidence.group(2).trim();
            if ("attack style".equals(name))
            {
                facts.attackStyle = value;
            }
            else if ("elemental weakness".equals(name))
            {
                facts.weakness = value;
            }
            else if ("elemental weakness bonus".equals(name))
            {
                facts.weaknessBonus = value;
            }
        }

        for (String sentence : sentences(grounding))
        {
            String lower = normalize(sentence);
            if (facts.requiredSentence.isEmpty() && lower.contains(" is required"))
            {
                facts.requiredSentence = sentence;
                Matcher required = REQUIRED_ITEMS.matcher(sentence);
                if (required.find())
                {
                    String items = required.group(1).replaceFirst("(?i)^an?\\s+", "");
                    for (String item : items.split("(?i)\\s+or\\s+"))
                    {
                        facts.requiredItems.add(item.trim());
                    }
                }
            }
            if (facts.protectionPrayerSentence.isEmpty() &&
                lower.contains("protect from"))
            {
                facts.protectionPrayerSentence = sentence;
            }
            if (facts.usefulSupplySentence.isEmpty() &&
                (lower.contains("herb sack") || lower.contains("seed box") ||
                    lower.contains("emergency teleport") || lower.contains("bring food")))
            {
                facts.usefulSupplySentence = sentence;
            }
            if (facts.locationSentence.isEmpty() &&
                (lower.contains(" found in ") || lower.contains(" located in ") ||
                    lower.startsWith("found in ") || lower.startsWith("located in ")))
            {
                facts.locationSentence = sentence;
            }
            if (facts.riskSentence.isEmpty() &&
                (lower.contains(" wilderness") || lower.contains("player killer")))
            {
                facts.riskSentence = sentence;
            }
            if (facts.accessSentence.isEmpty() &&
                (lower.contains("monkey bars") ||
                    (lower.contains("requires") && lower.contains("agility"))))
            {
                facts.accessSentence = sentence;
            }
            if (facts.combatAdviceSentence.isEmpty() &&
                lower.contains("recommended to use") &&
                (lower.contains("weapon") || lower.contains("magic")))
            {
                facts.combatAdviceSentence = sentence;
            }
        }
        return facts;
    }

    private static boolean hasActionableGuidance(String normalizedAnswer)
    {
        if (normalizedAnswer.split(" ").length < 12)
        {
            return false;
        }
        return normalizedAnswer.matches(".*\\b(?:go|use|bring|wear|kill|fight|attack|weakness|" +
            "location|found|safespot|wilderness|teleport|prayer|gear|route|protect)\\b.*");
    }

    private static List<String> sentences(String text)
    {
        List<String> sentences = new ArrayList<>();
        for (String value : text.split("(?<=[.!?])\\s+|\\r?\\n"))
        {
            String sentence = value.replaceFirst("^EXCERPT:\\s*", "")
                .replaceFirst("^[-*]\\s*", "").trim();
            if (sentence.length() >= 12 && sentence.length() <= 350 &&
                !sentence.startsWith("SOURCE:") && !sentence.startsWith("URL:"))
            {
                sentences.add(sentence);
            }
        }
        return sentences;
    }

    private static VerifiedLocation selectDestination(String assignedArea,
        List<VerifiedLocation> destinations)
    {
        if (destinations.isEmpty())
        {
            return null;
        }
        String normalizedArea = normalize(assignedArea);
        if (!normalizedArea.isEmpty() && !normalizedArea.startsWith("none"))
        {
            for (VerifiedLocation destination : destinations)
            {
                if (matchesAssignedArea(normalizedArea, destination))
                {
                    return destination;
                }
            }
        }
        return destinations.get(0);
    }

    private static boolean matchesAssignedArea(String normalizedArea,
        VerifiedLocation destination)
    {
        if (normalizedArea.contains(normalize(destination.getName())) ||
            normalize(destination.getName()).contains(normalizedArea))
        {
            return true;
        }
        for (String alias : destination.getAliases())
        {
            if (normalizedArea.contains(normalize(alias)) ||
                normalize(alias).contains(normalizedArea))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean containsDestination(String answer,
        List<VerifiedLocation> destinations)
    {
        String normalized = normalize(answer);
        for (VerifiedLocation destination : destinations)
        {
            if (normalized.contains(normalize(destination.getName())))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String text, List<String> values)
    {
        for (String value : values)
        {
            if (text.contains(normalize(value)))
            {
                return true;
            }
        }
        return false;
    }

    private static String equippedRequiredItem(String equipment, List<String> requiredItems)
    {
        String normalizedEquipment = normalize(equipment);
        for (String item : requiredItems)
        {
            if (normalizedEquipment.contains(normalize(item)))
            {
                return item;
            }
        }
        return "";
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ENGLISH)
            .replace('\u2019', '\'').replaceAll("[^a-z0-9%]+", " ").trim();
    }

    static final class Result
    {
        private final String answer;
        private final List<VerifiedLocation> destinations;
        private final boolean replaced;

        Result(String answer, List<VerifiedLocation> destinations, boolean replaced)
        {
            this.answer = answer;
            this.destinations = destinations;
            this.replaced = replaced;
        }

        String getAnswer()
        {
            return answer;
        }

        List<VerifiedLocation> getDestinations()
        {
            return destinations;
        }

        boolean wasReplaced()
        {
            return replaced;
        }
    }

    private static final class Facts
    {
        private final List<VerifiedLocation> destinations;
        private final List<String> requiredItems = new ArrayList<>();
        private String task = "";
        private String remaining = "";
        private String assignedArea = "";
        private String equipment = "";
        private String attackStyle = "";
        private String weakness = "";
        private String weaknessBonus = "";
        private String requiredSentence = "";
        private String protectionPrayerSentence = "";
        private String usefulSupplySentence = "";
        private String preferredDestinationId = "";
        private String routeInstruction = "";
        private String locationSentence = "";
        private String riskSentence = "";
        private String accessSentence = "";
        private String combatAdviceSentence = "";

        Facts(List<VerifiedLocation> destinations)
        {
            this.destinations = destinations;
        }
    }
}
