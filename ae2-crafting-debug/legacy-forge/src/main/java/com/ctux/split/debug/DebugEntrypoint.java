package com.ctux.split.debug;

import static com.ctux.split.debug.DebugRuntime.client;
import static com.ctux.split.debug.DebugRuntime.server;
import static com.ctux.split.debug.DebugRuntime.start;
import static com.ctux.split.debug.DebugRuntime.stop;

import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("ae2craftingdebug")
public final class DebugEntrypoint {
    public DebugEntrypoint() {
        MinecraftForge.EVENT_BUS.addListener(
                (ServerStartedEvent event) -> server = start(Side.SERVER));
        MinecraftForge.EVENT_BUS.addListener(
                (ServerStoppedEvent event) -> {
                    stop(Side.SERVER, server);
                    server = null;
                });
        if (FMLEnvironment.dist.isClient()) Client.register();
    }

    private static final class Client {
        static void register() {
            SessionEvents.register(
                    () -> {
                        stop(Side.CLIENT, client);
                        client = start(Side.CLIENT);
                    },
                    () -> {
                        stop(Side.CLIENT, client);
                        client = null;
                    });
            MinecraftForge.EVENT_BUS.addListener(
                    (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                            com.ctux.split.debug.client.CraftingScreens.observe();
                    });
        }
    }

    static java.nio.file.Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    static java.util.Optional<String> version(String id) {
        return ModList.get()
                .getModContainerById(id)
                .map(container -> container.getModInfo().getVersion().toString());
    }
}
