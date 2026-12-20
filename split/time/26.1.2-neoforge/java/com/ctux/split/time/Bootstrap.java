package com.ctux.split.time;

import com.ctux.ae2craftingtime.mc1201.ProviderLocateCommand;
import com.ctux.ae2craftingtime.mc1201.StatsNetwork;
import com.ctux.ae2craftingtime.mc1201.TimeModIds;
import com.ctux.ae2craftingtime.mc1201.net.ProviderHighlightS2C;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.LoggerFactory;

@Mod(TimeModIds.ID)
public final class Bootstrap {
    public Bootstrap(IEventBus modBus, ModContainer modContainer) {
        LoggerFactory.getLogger(TimeModIds.ID).info("AE2 split bootstrap: {} {}", TimeModIds.ID, TimeVersion.VALUE);
        com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime.enableCoreOwnership();
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.start("26.1.2-neoforge",
                net.neoforged.fml.loading.FMLLoader.getCurrent().getDist().isClient(), "neoforge",
                id -> net.neoforged.fml.ModList.get().getModContainerById(id)
                        .map(mod -> mod.getModInfo().getVersion().toString()).orElse(null),
                com.ctux.ae2craftingtime.integration.IntegrationMixinPlugin.snapshot());
        TimeRuntime.register();
        if (net.neoforged.fml.loading.FMLLoader.getCurrent().getDist().isClient()) {
            com.ctux.split.time.client.TimeCoreSettingsAdapter.install();
            com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeClient.registerConfigScreen(modContainer);
        }
        modBus.addListener(StatsNetwork::register);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> TimeRuntime.prepareWorld());
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> TimeRuntime.configured());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> TimeRuntime.stopped());
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> TimeRuntime.stopping());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> TimeRuntime.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) TimeRuntime.logout(player);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) TimeRuntime.login(player);
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> {
            event.getDispatcher().register(
                ProviderLocateCommand.build((source, id) -> ProviderLocateCommand.locate(source, id,
                        (player, highlight) -> StatsNetwork.sendTo(player, new ProviderHighlightS2C(
                                highlight.networkId(), highlight.dimensionId(), highlight.positions(),
                                highlight.outputId(), highlight.durationSeconds(), highlight.plateOnly(),
                                highlight.displayKey(), highlight.chatLocate())))));
            TimeRuntime.commandRegistered();
        });
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.summary();
        com.ctux.ae2craftingtime.core.SplitCapabilities.functional("ae2craftingtime");
    }
}
