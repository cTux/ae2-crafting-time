package com.ctux.split.time;

import com.ctux.ae2craftingtime.mc1201.ProviderLocateCommand;
import com.ctux.ae2craftingtime.mc1201.StatsNetwork;
import com.ctux.ae2craftingtime.mc1201.TimeModIds;
import com.ctux.ae2craftingtime.mc1201.net.ProviderHighlightS2C;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.LoggerFactory;

public final class Bootstrap implements ModInitializer {
    @Override public void onInitialize() {
        LoggerFactory.getLogger(TimeModIds.ID).info("AE2 split bootstrap: {} {}", TimeModIds.ID, TimeVersion.VALUE);
        var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
        com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime.enableCoreOwnership();
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.start("1.20.1-fabric",
                loader.getEnvironmentType() == net.fabricmc.api.EnvType.CLIENT, "fabricloader",
                id -> loader.getModContainer(id)
                        .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse(null),
                com.ctux.ae2craftingtime.integration.IntegrationMixinPlugin.snapshot());
        TimeRuntime.register();
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.required("network-registration", StatsNetwork::registerServer);
        ServerLifecycleEvents.SERVER_STARTING.register(server -> TimeRuntime.prepareWorld());
        ServerLifecycleEvents.SERVER_STARTED.register(server -> TimeRuntime.configured());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TimeRuntime.stopped());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> TimeRuntime.stopping());
        ServerTickEvents.END_SERVER_TICK.register(TimeRuntime::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> TimeRuntime.login(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TimeRuntime.logout(handler.getPlayer()));
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            dispatcher.register(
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
