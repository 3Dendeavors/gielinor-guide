package com.gielinorguide;

import java.lang.reflect.Method;
import net.runelite.client.config.ConfigItem;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PrivacyDefaultsTest
{
    private final GielinorGuideConfig config = new GielinorGuideConfig()
    {
    };

    @Test
    public void allExternalDataSharingStartsDisabled()
    {
        assertFalse(config.enableExternalRequests());
        assertFalse(config.shareAllContext());
        assertFalse(config.shareLocation());
        assertFalse(config.shareSkills());
        assertFalse(config.shareCompletedQuests());
        assertFalse(config.shareInventory());
        assertFalse(config.shareEquipment());
        assertFalse(config.shareBank());
        assertFalse(config.shareSlayerTask());
    }

    @Test
    public void apiKeyStartsEmptyAndUsesMaskedConfigurationField() throws Exception
    {
        assertEquals("", config.openAiApiKey());
        Method keyMethod = GielinorGuideConfig.class.getMethod("openAiApiKey");
        ConfigItem item = keyMethod.getAnnotation(ConfigItem.class);
        assertTrue(item.secret());
        assertEquals("gpt-5.6-terra", config.openAiModel());
    }

    @Test
    public void everySharingOptionCarriesThirdPartyWarning() throws Exception
    {
        String[] methods = {
            "enableExternalRequests",
            "shareAllContext",
            "shareLocation",
            "shareSkills",
            "shareCompletedQuests",
            "shareInventory",
            "shareEquipment",
            "shareBank",
            "shareSlayerTask"
        };

        for (String methodName : methods)
        {
            ConfigItem item = GielinorGuideConfig.class.getMethod(methodName)
                .getAnnotation(ConfigItem.class);
            assertEquals(GielinorGuideConfig.THIRD_PARTY_WARNING, item.warning());
        }
    }
}
