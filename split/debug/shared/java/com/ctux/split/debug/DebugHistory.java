package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/** One logical session. Only typed actions survive, never a Throwable or a game object. */
final class DebugHistory {
    private static final int LIMIT = 24;
    record Entry(long at, DebugEvent event, CraftingTrail.Step step) {
        String describe(long now) {
            long age = TimeUnit.NANOSECONDS.toMillis(now - at);
            String prefix = "-" + age + "ms ";
            if (step != null) return prefix + step.description();
            return prefix + (event.module() + " " + event.kind() + " " + event.outcome())
                    .toLowerCase(Locale.ROOT).replace('_', ' ')
                    + (event.resource() == null ? "" : " (" + event.resource() + ")");
        }
    }

    private final ArrayDeque<Entry> recent = new ArrayDeque<>();

    private Entry screenFeatures;

    synchronized void remember(Entry entry) {
        switch (entry.event().kind()) {
            case STARTUP, CAPABILITY, INTEGRATION_SELECTED, SESSION_CLOSED -> { return; }
            case REQUEST_SENT, REPLY_RECEIVED -> recent.removeIf(old ->
                    old.event().kind() == entry.event().kind()
                    && old.event().module() == entry.event().module()
                    && old.event().outcome() == entry.event().outcome()
                    && java.util.Objects.equals(old.event().resource(), entry.event().resource()));
            default -> { }
        }
        // Compress the summary only. The writer still emits every original JSONL event.
        var step = entry.step();
        if (step != null) {
            switch (step.action()) {
                case SCREEN_OPENED -> screenFeatures = null;
                case FEATURE_ENABLED -> {
                    recent.remove(screenFeatures);
                    screenFeatures = entry;
                }
                case AMOUNT_CONFIRMED -> {
                    if (!recent.isEmpty() && step.equals(recent.getLast().step())) recent.removeLast();
                }
                default -> { }
            }
        }
        if (recent.size() == LIMIT) recent.removeFirst();
        recent.addLast(entry);
    }

    synchronized List<Entry> snapshot() {
        return List.copyOf(recent);
    }

    // Keep whole steps, newest first when space runs out. The displayed order stays chronological.
    static String actions(List<Entry> recent, long now, int budget) {
        if (recent.isEmpty()) return "none recorded";
        var parts = new ArrayDeque<String>();
        for (int i = recent.size() - 1; i >= 0; i--) {
            String part = recent.get(i).describe(now);
            budget -= part.length() + 4;
            if (budget < 0) {
                parts.addFirst("...");
                break;
            }
            parts.addFirst(part);
        }
        return String.join(" -> ", parts);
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
