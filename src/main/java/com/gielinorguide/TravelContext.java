package com.gielinorguide;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.runelite.api.coords.WorldPoint;

public final class TravelContext
{
    private final int magicLevel;
    private final Map<String, Integer> inventoryItems;
    private final Map<String, Integer> equipmentItems;
    private final Map<String, Integer> bankItems;
    private final boolean bankSnapshotAvailable;
    private final WorldPoint currentLocation;

    public TravelContext(int magicLevel, Map<String, Integer> inventoryItems,
        Map<String, Integer> bankItems, boolean bankSnapshotAvailable)
    {
        this(magicLevel, inventoryItems, Collections.emptyMap(), bankItems,
            bankSnapshotAvailable, null);
    }

    public TravelContext(int magicLevel, Map<String, Integer> inventoryItems,
        Map<String, Integer> equipmentItems, Map<String, Integer> bankItems,
        boolean bankSnapshotAvailable)
    {
        this(magicLevel, inventoryItems, equipmentItems, bankItems,
            bankSnapshotAvailable, null);
    }

    public TravelContext(int magicLevel, Map<String, Integer> inventoryItems,
        Map<String, Integer> equipmentItems, Map<String, Integer> bankItems,
        boolean bankSnapshotAvailable, WorldPoint currentLocation)
    {
        this.magicLevel = magicLevel;
        this.inventoryItems = immutableCopy(inventoryItems);
        this.equipmentItems = immutableCopy(equipmentItems);
        this.bankItems = immutableCopy(bankItems);
        this.bankSnapshotAvailable = bankSnapshotAvailable;
        this.currentLocation = currentLocation;
    }

    public int getMagicLevel()
    {
        return magicLevel;
    }

    public boolean isBankSnapshotAvailable()
    {
        return bankSnapshotAvailable;
    }

    public WorldPoint getCurrentLocation()
    {
        return currentLocation;
    }

    public int inventoryQuantity(Predicate<String> nameMatcher)
    {
        return quantity(inventoryItems, nameMatcher);
    }

    public int bankQuantity(Predicate<String> nameMatcher)
    {
        return quantity(bankItems, nameMatcher);
    }

    public int equipmentQuantity(Predicate<String> nameMatcher)
    {
        return quantity(equipmentItems, nameMatcher);
    }

    public int totalQuantity(Predicate<String> nameMatcher)
    {
        return inventoryQuantity(nameMatcher) + equipmentQuantity(nameMatcher) +
            bankQuantity(nameMatcher);
    }

    public int carriedQuantity(Predicate<String> nameMatcher)
    {
        return inventoryQuantity(nameMatcher) + equipmentQuantity(nameMatcher);
    }

    private static int quantity(Map<String, Integer> items, Predicate<String> nameMatcher)
    {
        int total = 0;
        for (Map.Entry<String, Integer> item : items.entrySet())
        {
            if (nameMatcher.test(item.getKey()))
            {
                total += item.getValue();
            }
        }
        return total;
    }

    private static Map<String, Integer> immutableCopy(Map<String, Integer> source)
    {
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }
}
