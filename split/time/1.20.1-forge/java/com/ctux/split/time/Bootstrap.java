package com.ctux.split.time;

import com.ctux.ae2craftingtime.mc1201.ProviderLocateCommand;
import com.ctux.ae2craftingtime.mc1201.StatsNetwork;
import com.ctux.ae2craftingtime.mc1201.TimeModIds;
import com.ctux.ae2craftingtime.mc1201.net.ProviderHighlightS2C;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

@Mod(TimeModIds.ID)
public final class Bootstrap {
    public Bootstrap() {
        LoggerFactory.getLogger(TimeModIds.ID).info("AE2 split bootstrap: {} {}", TimeModIds.ID, TimeVersion.VALUE);
        com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime.enableCoreOwnership();
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.start("1.20.1-forge",
                net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient(), "forge",
                id -> net.minecraftforge.fml.ModList.get().getModContainerById(id)
                        .map(mod -> mod.getModInfo().getVersion().toString()).orElse(null),
                com.ctux.ae2craftingtime.integration.IntegrationMixinPlugin.snapshot());
        TimeRuntime.register();
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.required("network-registration", StatsNetwork::register);
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> TimeRuntime.prepareWorld());
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> TimeRuntime.configured());
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> TimeRuntime.stopped());
        MinecraftForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> TimeRuntime.stopping());
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) TimeRuntime.tick(event.getServer());
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) TimeRuntime.logout(player);
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) TimeRuntime.login(player);
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> {
            event.getDispatcher().register(
                ProviderLocateCommand.build((source, id) -> ProviderLocateCommand.locate(source, id,
                        (player, highlight) -> StatsNetwork.sendTo(player, new ProviderHighlightS2C(
                                highlight.networkId(), highlight.dimensionId(), highlight.positions(),
                                highlight.outputId(), highlight.durationSeconds(), highlight.plateOnly(),
                                highlight.displayKey(), highlight.chatLocate())))));
            TimeRuntime.commandRegistered();
        });
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            com.ctux.split.time.client.TimeCoreSettingsAdapter.install();
            com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeClient.registerConfigScreen();
        }
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.summary();
        com.ctux.ae2craftingtime.core.SplitCapabilities.functional("ae2craftingtime");
    }
}
