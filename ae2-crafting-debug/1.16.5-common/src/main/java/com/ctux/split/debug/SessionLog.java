package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.UUID;
import java.util.function.Function;
import org.apache.logging.log4j.LogManager;

public final class SessionLog {
    private static final String PROCESS = UUID.randomUUID().toString().replace("-", "");
    private static final EnumMap<DebugEvent.Side, DebugWriter> writers =
            new EnumMap<>(DebugEvent.Side.class);

    private static final EnumMap<DebugEvent.Side, DebugHistory> histories =
            new EnumMap<>(DebugEvent.Side.class);

    private SessionLog() {}

    public static synchronized void describe(net.minecraft.CrashReport report) {
        long now = System.nanoTime();
        histories.forEach(
                (side, history) ->
                        report.getSystemDetails()
                                .setDetail(
                                        "AE2 Crafting Debug " + side.name(),
                                        DebugHistory.actions(history.snapshot(), now, 1536)));
    }

    public static synchronized void open(
            DebugEvent.Side side, Path game, Function<String, String> version) {
        close(side);
        try {
            DebugWriter writer =
                    new DebugWriter(
                            game.resolve("logs/ae2-crafting"),
                            DebugLimits.DEFAULT,
                            side,
                            PROCESS,
                            message -> LogManager.getLogger("ae2craftingdebug").warn(message));
            var history = new DebugHistory();
            histories.put(side, history);
            DebugHub.install(
                    side,
                    event -> {
                        writer.submit(event);
                        history.remember(new DebugHistory.Entry(System.nanoTime(), event, null));
                    });
            writers.put(side, writer);
            for (String id :
                    new String[] {
                        "ae2craftingcore",
                        "ae2craftingtime",
                        "ae2craftingguide",
                        "ae2issuesmonitor",
                        "ae2craftingdebug",
                        "appliedenergistics2",
                        "minecraft",
                        "fabric",
                        "forge",
                        "ae2wtlib",
                        "cloth-config2",
                        "jei",
                        "aeinfinitybooster",
                        "advancedperipherals",
                        "computercraft"
                    }) {
                String found = version.apply(id);
                String label =
                        found == null
                                ? "missing"
                                : found.toLowerCase(java.util.Locale.ROOT).replace('+', '_');
                String resource = "ae2craftingdebug:version/" + id + "/";
                if (DebugEvent.safeResource(resource + label) == null) label = "unknown";
                writer.submit(
                        DebugEvent.of(
                                side,
                                DebugEvent.Module.DEBUG,
                                DebugEvent.Kind.STARTUP,
                                null,
                                resource + label,
                                found == null
                                        ? DebugEvent.Outcome.MISSING
                                        : DebugEvent.Outcome.AVAILABLE));
            }
        } catch (IOException e) {
            LogManager.getLogger("ae2craftingdebug").warn("Cannot open local crafting log", e);
        }
    }

    public static synchronized void close(DebugEvent.Side side) {
        histories.remove(side);
        DebugWriter writer = writers.remove(side);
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
}
