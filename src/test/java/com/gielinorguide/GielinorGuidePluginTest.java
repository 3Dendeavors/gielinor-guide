package com.gielinorguide;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public final class GielinorGuidePluginTest
{
    private GielinorGuidePluginTest()
    {
    }

    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(GielinorGuidePlugin.class);
        RuneLite.main(args);
    }
}
