package com.ctux.split.time.client;

import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.split.core.client.CoreClientSettings;
import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override public void onInitializeClient() {
        TimeCoreSettingsAdapter.install();
        new com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeClient().onInitializeClient();
    }
}
