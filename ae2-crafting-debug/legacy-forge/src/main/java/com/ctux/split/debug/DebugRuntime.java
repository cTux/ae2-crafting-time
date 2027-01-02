package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import com.ctux.ae2craftingtime.core.DebugHub;
import java.io.IOException;
import java.util.UUID;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.LoggerFactory;

@Mod("ae2craftingdebug")
public final class DebugRuntime {
    private static final String PROCESS = UUID.randomUUID().toString().replace("-", "");
    private static volatile DebugWriter client;
    private static volatile DebugWriter server;

    public DebugRuntime() {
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

    private static DebugWriter start(Side side) {
        var log = LoggerFactory.getLogger("ae2craftingdebug");
        try {
            var writer =
                    new DebugWriter(
                            FMLPaths.GAMEDIR.get().resolve("logs/ae2-crafting"),
                            DebugLimits.DEFAULT,
                            side,
                            PROCESS,
                            log::warn);
            DebugHub.install(side, writer::submit);
            for (var id :
                    new String[] {
                        "ae2craftingcore",
                        "ae2craftingtime",
                        "ae2craftingguide",
                        "ae2issuesmonitor",
                        "ae2craftingdebug",
                        "ae2",
                        "minecraft"
                    }) {
                var mod = ModList.get().getModContainerById(id);
                var version =
                        mod.map(container -> container.getModInfo().getVersion().toString())
                                .orElse("missing");
                writer.submit(
                        DebugEvent.of(
                                side,
                                DebugEvent.Module.DEBUG,
                                DebugEvent.Kind.STARTUP,
                                null,
                                DebugEvent.safeResource(
                                        "ae2craftingdebug:version/" + id + "/" + version),
                                mod.isPresent()
                                        ? DebugEvent.Outcome.AVAILABLE
                                        : DebugEvent.Outcome.MISSING));
            }
            return writer;
        } catch (IOException failure) {
            log.warn("Cannot open local crafting log", failure);
            return null;
        }
    }

    private static void stop(Side side, DebugWriter writer) {
        if (writer == null) return;
        DebugHub.close(side);
        writer.submit(
                DebugEvent.of(
                        side,
                        DebugEvent.Module.DEBUG,
                        DebugEvent.Kind.SESSION_CLOSED,
                        null,
                        null,
                        DebugEvent.Outcome.COMPLETED));
        writer.close();
    }

    public static CraftingTrail clientTrail() {
        var current = client;
        return current == null ? null : current.trail;
    }

    public static void describeCrash(net.minecraft.SystemReport report, Throwable cause) {
        var local = client;
        var remote = server;
        if (local != null)
            report.setDetail("AE2 Crafting Debug - recent client actions", local.actions());
        if (remote != null)
            report.setDetail("AE2 Crafting Debug - recent server actions", remote.actions());
        report.setDetail(
                "AE2 Crafting Debug - likely origin",
                DebugHistory.crashOrigin(
                        cause,
                        frame -> {
                            String id = frame.getModuleName();
                            return id != null && ModList.get().isLoaded(id) ? id : null;
                        }));
    }
}
