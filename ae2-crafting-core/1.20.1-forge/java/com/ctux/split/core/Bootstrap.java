package com.ctux.split.core;

import com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData;
import com.ctux.ae2craftingtime.mc1201.IssueService;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.ProviderStartTracker;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import com.ctux.ae2craftingtime.integration.CoreIntegrationRuntime;
import com.ctux.ae2craftingtime.mc1201.ChanceOutputHooks;
import com.ctux.ae2craftingtime.mc1201.MekanismSawmillChanceDetector;
import com.ctux.split.core.net.CoreSettingsForgeNetwork;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

@Mod("ae2craftingcore")
@SuppressWarnings("removal")
public final class Bootstrap {
    private static final String CONFIG_FILE = "ae2craftingtime-common.toml";

    public Bootstrap() {
        LoggerFactory.getLogger("ae2craftingcore").info("AE2 split bootstrap: ae2craftingcore " + CoreVersion.VALUE);
        ServerOptionsRuntime.enableCoreOwnership();
        CoreIntegrationRuntime.initialize("forge");
        if (net.minecraftforge.fml.ModList.get().isLoaded("mekanism"))
            ChanceOutputHooks.install(MekanismSawmillChanceDetector::detect);
        IssueService.register();
        CoreSettingsForgeNetwork.register();
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
            com.ctux.split.core.client.ForgeClientEntrypoint.initialize();
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> ProfilerBridge.beginServer(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener(this::started);
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            ProfilerBridge.endServer(event.getServer());
            ServerOptionsRuntime.clear();
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                ProfilerBridge.flushCompletedSamples();
                ProviderStartTracker.endTick();
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> {
            ProfilerBridge.clearChanceEvidence();
            ProfilerBridge.flushCompletedSamples();
            ProviderStartTracker.clearAll();
        });
    }

    private void started(ServerStartedEvent event) {
        ServerOptionsRuntime.initializeCore(event.getServer(),
                net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE));
        com.ctux.ae2craftingtime.mc1201.IntegrationLog.configuration();
        var data = event.getServer().overworld().getDataStorage()
                .computeIfAbsent(Ae2CraftingTimeSavedData::load, Ae2CraftingTimeSavedData::new,
                        Ae2CraftingTimeSavedData.FILE_ID);
        ProfilerBridge.load(data);
    }
}

