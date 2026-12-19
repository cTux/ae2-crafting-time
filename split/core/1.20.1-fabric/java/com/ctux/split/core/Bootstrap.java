package com.ctux.split.core;

import com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeConfig;
import com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData;
import com.ctux.ae2craftingtime.mc1201.IssueService;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.ProviderStartTracker;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import com.ctux.ae2craftingtime.integration.CoreIntegrationRuntime;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class Bootstrap implements ModInitializer {
    private static final String CONFIG_FILE = "ae2craftingtime-common.toml";

    @Override
    public void onInitialize() {
        LoggerFactory.getLogger("ae2craftingcore").info("AE2 split bootstrap: ae2craftingcore " + CoreVersion.VALUE);
        CoreIntegrationRuntime.initialize("fabricloader");
        IssueService.register();
        Ae2CraftingTimeConfig.load(FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE));
        ServerLifecycleEvents.SERVER_STARTING.register(ProfilerBridge::beginServer);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ServerOptionsRuntime.initialize(server, FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE));
            com.ctux.ae2craftingtime.mc1201.IntegrationLog.configuration();
            var data = server.overworld().getDataStorage()
                    .computeIfAbsent(Ae2CraftingTimeSavedData::load, Ae2CraftingTimeSavedData::new,
                            Ae2CraftingTimeSavedData.FILE_ID);
            ProfilerBridge.load(data);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ProfilerBridge.flushCompletedSamples();
            ProviderStartTracker.endTick();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            ProfilerBridge.flushCompletedSamples();
            ProviderStartTracker.clearAll();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ProfilerBridge.endServer(server);
            ServerOptionsRuntime.clear();
        });
    }
}

