package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;

public final class PlayerContextProvider
{
    private final Client client;
    private final ClientThread clientThread;
    private final GielinorGuideConfig config;
    private volatile String bankSummary;
    private volatile Map<String, Integer> bankItems;
    private volatile Map<String, Integer> inventoryItems = Collections.emptyMap();
    private volatile Map<String, Integer> equipmentItems = Collections.emptyMap();
    private volatile int magicLevel = 1;
    private volatile WorldPoint currentLocation;

    public PlayerContextProvider(Client client, ClientThread clientThread, GielinorGuideConfig config)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.config = config;
    }

    public void capture(Consumer<String> callback)
    {
        boolean all = config.shareAllContext();
        boolean location = all || config.shareLocation();
        boolean skills = all || config.shareSkills();
        boolean quests = all || config.shareCompletedQuests();
        boolean inventory = all || config.shareInventory();
        boolean equipment = all || config.shareEquipment();
        boolean bank = all || config.shareBank();

        if (!location && !skills && !quests && !inventory && !equipment && !bank)
        {
            callback.accept("No player context was shared.");
            return;
        }

        clientThread.invokeLater(() ->
        {
            StringBuilder context = new StringBuilder("Player context explicitly enabled in RuneLite settings:\n");
            if (location)
            {
                WorldPoint point = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
                context.append("- Current location: ")
                    .append(point == null ? "unavailable" : point.getX() + ", " + point.getY() + ", plane " + point.getPlane())
                    .append('\n');
            }
            if (skills)
            {
                List<String> values = new ArrayList<>();
                for (Skill skill : Skill.values())
                {
                    values.add(skill.getName() + " " + client.getRealSkillLevel(skill) +
                        " (" + client.getSkillExperience(skill) + " XP)");
                }
                context.append("- Real skill levels: ").append(String.join(", ", values)).append('\n');
                context.append("- Combat level: ")
                    .append(client.getLocalPlayer() == null
                        ? "unavailable" : client.getLocalPlayer().getCombatLevel())
                    .append('\n');
            }
            if (quests)
            {
                List<String> completed = new ArrayList<>();
                for (Quest quest : Quest.values())
                {
                    if (quest.getState(client) == QuestState.FINISHED)
                    {
                        completed.add(quest.getName());
                    }
                }
                context.append("- Completed quests: ")
                    .append(completed.isEmpty() ? "none found" : String.join(", ", completed)).append('\n');
            }
            if (inventory)
            {
                context.append("- Inventory: ").append(summarizeContainer(InventoryID.INV)).append('\n');
            }
            if (equipment)
            {
                context.append("- Equipment: ").append(summarizeContainer(InventoryID.WORN)).append('\n');
            }
            if (bank)
            {
                ItemContainer currentBank = client.getItemContainer(InventoryID.BANK);
                if (currentBank != null)
                {
                    storeBankSnapshot(currentBank);
                }
                context.append("- Bank snapshot: ")
                    .append(bankSummary == null
                        ? "unavailable; open the bank once after enabling bank sharing"
                        : bankSummary)
                    .append('\n');
            }
            callback.accept(context.toString());
        });
    }

    public void captureSkillLevels(Consumer<Map<Skill, Integer>> callback)
    {
        clientThread.invokeLater(() ->
        {
            Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
            for (Skill skill : Skill.values())
            {
                levels.put(skill, client.getRealSkillLevel(skill));
            }
            callback.accept(levels);
        });
    }

    public void captureTravelContext(Consumer<TravelContext> callback)
    {
        clientThread.invokeLater(() ->
        {
            ItemContainer inventory = client.getItemContainer(InventoryID.INV);
            ItemContainer equipment = client.getItemContainer(InventoryID.WORN);
            if (inventory != null)
            {
                inventoryItems = immutableItemCounts(inventory);
            }
            if (equipment != null)
            {
                equipmentItems = immutableItemCounts(equipment);
            }
            if (isBankSharingEnabled())
            {
                ItemContainer currentBank = client.getItemContainer(InventoryID.BANK);
                if (currentBank != null)
                {
                    storeBankSnapshot(currentBank);
                }
            }
            callback.accept(new TravelContext(
                magicLevel,
                inventoryItems,
                equipmentItems,
                bankItems == null ? Collections.emptyMap() : bankItems,
                bankItems != null,
                currentLocation));
        });
    }

    public void updateLocalSnapshot(int inventoryId, ItemContainer container)
    {
        if (inventoryId == InventoryID.BANK)
        {
            updateBankSnapshot(container);
        }
        else if (inventoryId == InventoryID.INV)
        {
            inventoryItems = immutableItemCounts(container);
        }
        else if (inventoryId == InventoryID.WORN)
        {
            equipmentItems = immutableItemCounts(container);
        }
    }

    public void updateMagicLevel(int level)
    {
        magicLevel = level;
    }

    public void updateLocation(WorldPoint location)
    {
        currentLocation = location;
    }

    public void updateBankSnapshot(ItemContainer bank)
    {
        if (config.shareAllContext() || config.shareBank())
        {
            storeBankSnapshot(bank);
        }
    }

    public void clearBankSnapshot()
    {
        bankSummary = null;
        bankItems = null;
    }

    public boolean isBankSharingEnabled()
    {
        return config.shareAllContext() || config.shareBank();
    }

    public boolean hasBankSnapshot()
    {
        return bankItems != null;
    }

    private String summarizeContainer(int inventoryId)
    {
        ItemContainer container = client.getItemContainer(inventoryId);
        if (container == null)
        {
            return "unavailable";
        }
        return summarizeContainer(container);
    }

    private String summarizeContainer(ItemContainer container)
    {
        Map<String, Integer> counts = itemCounts(container);
        List<String> items = new ArrayList<>();
        for (Map.Entry<String, Integer> item : counts.entrySet())
        {
            items.add(item.getKey() + (item.getValue() == 1 ? "" : " x" + item.getValue()));
        }
        return items.isEmpty() ? "empty" : String.join(", ", items);
    }

    private Map<String, Integer> itemCounts(ItemContainer container)
    {
        Map<String, Integer> items = new LinkedHashMap<>();
        if (container == null)
        {
            return items;
        }
        for (Item item : container.getItems())
        {
            if (item.getId() >= 0 && item.getQuantity() > 0)
            {
                ItemComposition definition = client.getItemDefinition(item.getId());
                if (definition.getPlaceholderTemplateId() != -1)
                {
                    continue;
                }
                String name = definition.getName();
                if (name != null && !name.isEmpty() && !"null".equalsIgnoreCase(name))
                {
                    String normalized = name.toLowerCase(Locale.ENGLISH);
                    items.put(normalized, items.getOrDefault(normalized, 0) + item.getQuantity());
                }
            }
        }
        return items;
    }

    private void storeBankSnapshot(ItemContainer bank)
    {
        bankItems = immutableItemCounts(bank);
        bankSummary = summarizeCounts(bankItems);
    }

    private Map<String, Integer> immutableItemCounts(ItemContainer container)
    {
        return Collections.unmodifiableMap(new LinkedHashMap<>(itemCounts(container)));
    }

    private static String summarizeCounts(Map<String, Integer> counts)
    {
        List<String> items = new ArrayList<>();
        for (Map.Entry<String, Integer> item : counts.entrySet())
        {
            items.add(item.getKey() + (item.getValue() == 1 ? "" : " x" + item.getValue()));
        }
        return items.isEmpty() ? "empty" : String.join(", ", items);
    }
}
