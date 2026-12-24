package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

/** One logical session. Only typed actions survive, never a Throwable or a game object. */
final class DebugHistory {
    private final ArrayDeque<DebugEvent> recent = new ArrayDeque<>();

    synchronized void remember(DebugEvent event) {
        switch (event.kind()) {
            case STARTUP, CAPABILITY, INTEGRATION_SELECTED, SESSION_CLOSED -> { return; }
            default -> { }
        }
        if (recent.size() == 4) recent.removeFirst();
        recent.addLast(event);
    }

    synchronized List<DebugEvent> snapshot() {
        return List.copyOf(recent);
    }

    static String actions(List<DebugEvent> recent) {
        if (recent.isEmpty()) return "none recorded";
        return recent.stream().map(e -> (e.module() + " " + e.kind() + " " + e.outcome())
                .toLowerCase(Locale.ROOT).replace('_', ' ')
                + (e.resource() == null ? "" : " (" + e.resource() + ")"))
                .collect(Collectors.joining(" -> "));
    }

    static boolean unexpected(DebugEvent event) {
        return switch (event.kind()) {
            case INCIDENT_OPENED, SYNC_FAILED, MONITOR_UNAVAILABLE, GUIDE_MISSING,
                    GUIDE_NAVIGATION_FAILED, INTEGRATION_INCOMPATIBLE -> true;
            default -> event.outcome() == DebugEvent.Outcome.FAILED ||
                    event.outcome() == DebugEvent.Outcome.STALLED;
        };
    }

    static String crashOrigin(Throwable error, Function<StackTraceElement, String> lookup) {
        for (int depth = 0; depth < 16; depth++) {
            Throwable next = error.getCause();
            if (next == null) break;
            error = next;
        }
        for (var frame : error.getStackTrace()) {
            String name = frame.getClassName();
            if (platform(name)) continue;
            String id = lookup.apply(frame);
            if (id != null && id.matches("[a-z][a-z0-9_~-]{1,63}")) {
                return switch (id) {
                    case "ae2craftingcore", "ae2craftingtime", "ae2craftingguide",
                            "ae2issuesmonitor", "ae2craftingdebug" -> id + " (ours)";
                    default -> id + " (external)";
                };
            }
            return owner(name);
        }
        return "unknown";
    }

    static String exceptionOrigin(List<String> frames) {
        return frames.stream().filter(name -> !platform(name)).findFirst()
                .map(DebugHistory::owner).orElse("unknown");
    }

    private static boolean platform(String name) {
        return name.startsWith("java.") || name.startsWith("jdk.") || name.startsWith("sun.");
    }

    private static String owner(String name) {
        if (name.startsWith("com.ctux.split.time.")) return "ae2craftingtime (ours)";
        if (name.startsWith("com.ctux.split.guide.")) return "ae2craftingguide (ours)";
        if (name.startsWith("com.ctux.monitor.") || name.startsWith("com.ctux.split.monitor."))
            return "ae2issuesmonitor (ours)";
        if (name.startsWith("com.ctux.split.debug.")) return "ae2craftingdebug (ours)";
        if (name.startsWith("com.ctux.split.core.")) return "ae2craftingcore (ours)";
        if (name.startsWith("com.ctux.ae2craftingtime.")) return "Core or Time (ours)";
        if (name.startsWith("appeng.")) return "ae2 (external)";
        if (name.startsWith("net.minecraft.")) return "minecraft (external)";
        return "unknown";
    }
}
