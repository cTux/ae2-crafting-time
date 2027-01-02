package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import com.ctux.ae2craftingtime.core.DebugHub;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.LoggerFactory;

public final class DebugRuntime {
    private static final String PROCESS = UUID.randomUUID().toString().replace("-", "");
    static volatile DebugWriter client;
    static volatile DebugWriter server;

    static DebugWriter start(Side side) {
        var log = LoggerFactory.getLogger("ae2craftingdebug");
        try {
            var writer =
                    new DebugWriter(
                            DebugEntrypoint.gameDir().resolve("logs/ae2-crafting"),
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
                var mod = DebugEntrypoint.version(id);
                var version = mod.orElse("missing");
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

    static void stop(Side side, DebugWriter writer) {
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
                            return id != null && DebugEntrypoint.version(id).isPresent()
                                    ? id
                                    : null;
                        }));
    }
}
