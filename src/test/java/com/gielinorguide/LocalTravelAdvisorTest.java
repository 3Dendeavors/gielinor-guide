package com.gielinorguide;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocalTravelAdvisorTest
{
    private final LocalTravelAdvisor advisor = new LocalTravelAdvisor(new LocationResolver());

    @Test
    public void recognizesGrandExchangeTravelQuestions()
    {
        assertTrue(advisor.supports("How do I get to the Grand Exchange?", Collections.emptyList()));
        assertTrue(advisor.supports("Fastest route to GE", Collections.emptyList()));
        assertTrue(advisor.supports("What's the fastest way to the GE?", Collections.emptyList()));
        assertTrue(advisor.supports("quickest 2 g.e.", Collections.emptyList()));
        assertTrue(advisor.supports("tp varrock ge", Collections.emptyList()));
        assertTrue(advisor.supports("where is grand exch", Collections.emptyList()));
        assertFalse(advisor.supports("What is sold at the GE?", Collections.emptyList()));
        assertTrue(advisor.supports("what's the fastest way to Falador", Collections.emptyList()));
    }

    @Test
    public void recommendsOwnedChargedRingFromBankFirst()
    {
        Map<String, Integer> bank = items("ring of wealth (5)", 10, "skills necklace (6)", 2);
        GuideResponse response = advisor.answer(new TravelContext(99, Collections.emptyMap(), bank, true));

        assertTrue(response.getAnswer().contains("10 available"));
        assertTrue(response.getAnswer().contains("charged ring of wealth"));
        assertTrue(response.getAnswer().contains("Gielinor Guide chose the bank item"));
        assertTrue(response.getDestinations().get(0).getId().equals("grand-exchange"));
        assertTrue(response.getRouting() == GuideResponse.Routing.AFTER_PREPARATION);
    }

    @Test
    public void unchargedRingFallsThroughToNextVerifiedRoute()
    {
        Map<String, Integer> bank = items("ring of wealth", 10, "skills necklace (4)", 2);
        GuideResponse response = advisor.answer(new TravelContext(99, Collections.emptyMap(), bank, true));

        assertTrue(response.getAnswer().contains("No charged ring of wealth was found"));
        assertTrue(response.getAnswer().contains("skills necklace"));
    }

    @Test
    public void usesVarrockSpellOnlyWhenLevelAndRunesAreAvailable()
    {
        Map<String, Integer> bank = items("air rune", 3, "fire rune", 1, "law rune", 1);
        GuideResponse response = advisor.answer(new TravelContext(25, Collections.emptyMap(), bank, true));
        assertTrue(response.getAnswer().contains("cast Varrock Teleport"));
    }

    @Test
    public void supportsWornImbuedRingAndNoSpaceNecklaceNames()
    {
        Map<String, Integer> equipment = items("ring of wealth (i3)", 1);
        GuideResponse wornRing = advisor.answer(new TravelContext(1, Collections.emptyMap(),
            equipment, Collections.emptyMap(), true));
        assertTrue(wornRing.getAnswer().contains("you are wearing"));
        assertTrue(wornRing.getRouting() == GuideResponse.Routing.ROUTE_NOW);

        Map<String, Integer> bank = items("skills necklace(4)", 1);
        GuideResponse necklace = advisor.answer(new TravelContext(1, Collections.emptyMap(), bank, true));
        assertTrue(necklace.getAnswer().contains("skills necklace"));
        assertTrue(necklace.getRouting() == GuideResponse.Routing.AFTER_PREPARATION);
    }

    @Test
    public void unavailableBankIsNotTreatedAsEmpty()
    {
        GuideResponse response = advisor.answer(new TravelContext(1,
            Collections.emptyMap(), Collections.emptyMap(), false));
        assertTrue(response.getAnswer().contains("have not scanned your bank"));
        assertTrue(response.getAnswer().contains("Shortest Path cannot inspect it"));
        assertFalse(response.getAnswer().contains("safe fallback is to walk"));
    }

    @Test
    public void alreadyAtGrandExchangeSkipsTeleportAndRoute()
    {
        GuideResponse response = advisor.answer(new TravelContext(99,
            Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(),
            true, new WorldPoint(3163, 3478, 0)));

        assertTrue(response.getAnswer().contains("already at the Grand Exchange"));
        assertTrue(response.getDestinations().isEmpty());
        assertTrue(response.getRouting() == GuideResponse.Routing.NONE);
    }

    @Test
    public void preparedTeleportBecomesReadyAfterWithdrawal()
    {
        TravelContext bankOnly = new TravelContext(1, Collections.emptyMap(),
            items("ring of wealth (5)", 4), true);
        TravelContext withdrawn = new TravelContext(1,
            items("ring of wealth (5)", 1), Collections.emptyMap(), true);

        assertFalse(advisor.hasPreparedTeleport(bankOnly));
        assertTrue(advisor.hasPreparedTeleport(withdrawn));
    }

    @Test
    public void faladorUsesBankedRingAndWaitsForWithdrawal()
    {
        Map<String, Integer> bank = items("ring of wealth (5)", 14);
        GuideResponse response = advisor.answer("fastest way to falador", Collections.emptyList(),
            new TravelContext(99, Collections.emptyMap(), bank, true));

        assertTrue(response.getAnswer().contains("14 available"));
        assertTrue(response.getAnswer().contains("Falador Park"));
        assertTrue(response.getRouting() == GuideResponse.Routing.AFTER_PREPARATION);
        assertTrue(response.getDestinations().get(0).getId().equals("falador"));
        assertFalse(advisor.hasPreparedTeleport(response.getDestinations().get(0),
            new TravelContext(99, Collections.emptyMap(), bank, true)));
        assertTrue(advisor.hasPreparedTeleport(response.getDestinations().get(0),
            new TravelContext(99, items("ring of wealth (5)", 1), Collections.emptyMap(), true)));
    }

    private static Map<String, Integer> items(Object... values)
    {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2)
        {
            result.put((String) values[i], (Integer) values[i + 1]);
        }
        return result;
    }
}
