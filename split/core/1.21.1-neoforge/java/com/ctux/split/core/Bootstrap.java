package com.ctux.split.core;

import com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData;
import com.ctux.ae2craftingtime.mc1201.IssueService;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.ProviderStartTracker;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import com.ctux.ae2craftingtime.integration.CoreIntegrationRuntime;
import com.ctux.split.core.net.CoreSettingsNeoNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.LoggerFactory;

@Mod("ae2craftingcore")
public final class Bootstrap {
    private static final String CONFIG_FILE = "ae2craftingtime-common.toml";

    public Bootstrap(IEventBus modBus, ModContainer modContainer) {
        LoggerFactory.getLogger("ae2craftingcore").info("AE2 split bootstrap: ae2craftingcore " + CoreVersion.VALUE);
        ServerOptionsRuntime.enableCoreOwnership();
        CoreIntegrationRuntime.initialize("neoforge");
        IssueService.register();
        modBus.addListener(CoreSettingsNeoNetwork::register);
        CoreSettingsNeoNetwork.install();
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
            com.ctux.split.core.client.NeoClientEntrypoint.initialize(modContainer);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> ProfilerBridge.beginServer(event.getServer()));
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            ProfilerBridge.endServer(event.getServer());
            ServerOptionsRuntime.clear();
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            ProfilerBridge.flushCompletedSamples();
            ProviderStartTracker.endTick();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> {
            ProfilerBridge.flushCompletedSamples();
            ProviderStartTracker.clearAll();
        });
    }

    private void started(ServerStartedEvent event) {
        ServerOptionsRuntime.initializeCore(event.getServer(),
                net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE));
        com.ctux.ae2craftingtime.mc1201.IntegrationLog.configuration();
        var data = event.getServer().overworld().getDataStorage()
                .computeIfAbsent(Ae2CraftingTimeSavedData.FACTORY, Ae2CraftingTimeSavedData.FILE_ID);
        ProfilerBridge.load(data);
    }
}

