package com.gielinorguide;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(GielinorGuideConfig.GROUP)
public interface GielinorGuideConfig extends Config
{
    String GROUP = "gielinor-guide";
    String PLAYER_CONTEXT_SECTION = "playerContext";
    String THIRD_PARTY_WARNING = "Sends OSRS Wiki search queries to the OSRS Wiki and sends your questions, conversation history, retrieved Wiki excerpts, and any player context you separately enable to OpenAI. These third-party services are not controlled or verified by RuneLite developers.";

    @ConfigSection(
        name = "Optional player context",
        description = "Choose which read-only game-state summaries may be sent to OpenAI.",
        position = 10
    )
    String playerContextSection = PLAYER_CONTEXT_SECTION;

    @ConfigItem(
        keyName = "enableExternalRequests",
        name = "Enable external requests",
        description = "Required opt-in. Sends search queries to the OSRS Wiki, then sends the question, Wiki excerpts, conversation history, and any separately enabled player context to OpenAI.",
        warning = THIRD_PARTY_WARNING,
        position = 0
    )
    default boolean enableExternalRequests()
    {
        return false;
    }

    @ConfigItem(
        keyName = "openAiApiKey",
        name = "OpenAI API key",
        description = "Your OpenAI Platform API key. The field is masked; the plugin never displays or logs it.",
        secret = true,
        position = 1
    )
    default String openAiApiKey()
    {
        return "";
    }

    @ConfigItem(
        keyName = "openAiModel",
        name = "OpenAI model",
        description = "Responses API model ID. gpt-5.6-terra with instant-style reasoning balances answer quality, latency, and cost.",
        position = 2
    )
    default String openAiModel()
    {
        return "gpt-5.6-terra";
    }

    @ConfigItem(
        keyName = "shareAllContext",
        name = "Share all player context",
        description = "Master opt-in. Includes location, skills, completed quests and diary tiers, inventory, equipment, the latest bank snapshot, and your active Slayer assignment. Public and private chat are never included.",
        warning = THIRD_PARTY_WARNING,
        position = 10,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareAllContext()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareLocation",
        name = "Share current location",
        description = "Includes your current world tile coordinates with OpenAI requests. Does not share your account name.",
        warning = THIRD_PARTY_WARNING,
        position = 11,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareLocation()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareSkills",
        name = "Share skill levels",
        description = "Includes the real level of every skill with OpenAI requests.",
        warning = THIRD_PARTY_WARNING,
        position = 12,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareSkills()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareCompletedQuests",
        name = "Share quests and diaries",
        description = "Includes the names of completed quests and achievement diary tiers with OpenAI requests.",
        warning = THIRD_PARTY_WARNING,
        position = 13,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareCompletedQuests()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareInventory",
        name = "Share inventory",
        description = "Includes inventory item names and quantities with OpenAI requests.",
        warning = THIRD_PARTY_WARNING,
        position = 14,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareInventory()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareEquipment",
        name = "Share equipment",
        description = "Includes equipped item names and quantities with OpenAI requests.",
        warning = THIRD_PARTY_WARNING,
        position = 15,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareEquipment()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareBank",
        name = "Share bank summary",
        description = "Includes bank item names and quantities from the latest bank snapshot in this plugin session. Open the bank once after enabling it.",
        warning = THIRD_PARTY_WARNING,
        position = 16,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareBank()
    {
        return false;
    }

    @ConfigItem(
        keyName = "shareSlayerTask",
        name = "Share Slayer assignment",
        description = "Includes the active Slayer task name, remaining count, initial count, and assigned area with OpenAI requests. Does not include chat messages.",
        warning = THIRD_PARTY_WARNING,
        position = 17,
        section = PLAYER_CONTEXT_SECTION
    )
    default boolean shareSlayerTask()
    {
        return false;
    }
}
