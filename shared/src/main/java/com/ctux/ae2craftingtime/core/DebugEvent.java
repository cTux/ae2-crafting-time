package com.ctux.ae2craftingtime.core;

import java.util.Objects;
import java.util.List;

/** Typed, bounded diagnostics. There is no free-form field map or exception message. */
public record DebugEvent(Side side, Module module, Kind kind, String correlation,
        String resource, Outcome outcome, int count, String failureType, List<String> frames) {
    public enum Side { CLIENT, SERVER }
    public enum Module { CORE, TIME, MONITOR, GUIDE, DEBUG }
    public enum Kind {
        STARTUP, CAPABILITY, INTEGRATION_SELECTED, INTEGRATION_HOOK, INTEGRATION_INCOMPATIBLE,
        JOB_STARTED, OUTPUT_ACCEPTED, JOB_CANCELLED, JOB_FINISHED, ESTIMATE, INCIDENT_OPENED,
        INCIDENT_RESOLVED, SUSPENSION, CONFIG_ACCEPTED, CONFIG_REJECTED,
        REQUEST_SENT, REPLY_RECEIVED, REQUEST_STALE, DISPLAY, NOTIFICATION, CONTROL,
        MONITOR_PAGE, MONITOR_DENIED, MONITOR_UNAVAILABLE, MONITOR_HIGHLIGHT,
        GUIDE_CHAPTER, GUIDE_MISSING, GUIDE_NAVIGATION_FAILED, SYNC_FAILED,
        EXCEPTION, DROPPED, WRITER_DISABLED, SESSION_CLOSED
    }
    public enum Outcome { NONE, ACCEPTED, REJECTED, STALE, DENIED, AVAILABLE, MISSING,
        STARTED, STALLED, RECOVERED, COMPLETED, CANCELLED, FAILED, SKIPPED, OBSERVED }

    public DebugEvent {
        Objects.requireNonNull(side);
        Objects.requireNonNull(module);
        Objects.requireNonNull(kind);
        Objects.requireNonNull(outcome);
        if (correlation != null && !correlation.matches("[a-f0-9]{32}"))
            throw new IllegalArgumentException("invalid correlation token");
        if (resource != null && !validResource(resource))
            throw new IllegalArgumentException("invalid resource identifier");
        if (count < 0 || count > 1_000_000)
            throw new IllegalArgumentException("invalid bounded count");
        frames = frames == null ? List.of() : List.copyOf(frames);
        if (kind == Kind.EXCEPTION) {
            if (resource != null || failureType == null || failureType.length() > 96 ||
                    !approvedValue(failureType, 96) || frames.size() > 4 ||
                    frames.stream().anyMatch(frame -> !approvedValue(frame, 128)))
                throw new IllegalArgumentException("invalid sanitized exception");
        } else if (failureType != null || !frames.isEmpty())
            throw new IllegalArgumentException("exception fields on ordinary event");
        if ((kind == Kind.JOB_STARTED || kind == Kind.JOB_FINISHED || kind == Kind.JOB_CANCELLED ||
                kind == Kind.OUTPUT_ACCEPTED) && correlation == null)
            throw new IllegalArgumentException("job event requires correlation");
        if (correlation != null && switch (kind) {
            case JOB_STARTED, OUTPUT_ACCEPTED, JOB_CANCELLED, JOB_FINISHED, ESTIMATE,
                    INCIDENT_OPENED, INCIDENT_RESOLVED, SUSPENSION, REQUEST_SENT, REPLY_RECEIVED,
                    REQUEST_STALE, DISPLAY, NOTIFICATION, CONTROL, SYNC_FAILED,
                    MONITOR_HIGHLIGHT -> false;
            default -> true;
        }) throw new IllegalArgumentException("event does not permit correlation");
        if (resource != null && (kind == Kind.DROPPED || kind == Kind.SESSION_CLOSED ||
                kind == Kind.WRITER_DISABLED))
            throw new IllegalArgumentException("event does not permit resource");
        if (count > 0 && kind != Kind.DROPPED && kind != Kind.MONITOR_PAGE &&
                kind != Kind.REPLY_RECEIVED && kind != Kind.ESTIMATE)
            throw new IllegalArgumentException("event does not permit count");
    }

    public static DebugEvent of(Side side, Module module, Kind kind, String correlation,
            String resource, Outcome outcome) {
        return new DebugEvent(side, module, kind, correlation, resource, outcome, 0, null, List.of());
    }

    public static DebugEvent failure(Side side, Module module, Throwable error) {
        Objects.requireNonNull(error);
        String type = approved(error.getClass().getName(), 96);
        var frames = java.util.Arrays.stream(error.getStackTrace()).limit(4)
                .map(frame -> approved(frame.getClassName() + "." + frame.getMethodName(), 128)).toList();
        return new DebugEvent(side, module, Kind.EXCEPTION, null, null, Outcome.FAILED,
                0, type, frames);
    }

    public static String safeResource(String candidate) {
        return validResource(candidate) ? candidate : null;
    }

    private static boolean validResource(String value) {
        if (value == null || value.length() > 96 ||
                !value.matches("[a-z0-9_.-]{2,}:[a-z0-9_./-]+")) return false;
        String path = value.substring(value.indexOf(':') + 1);
        return !path.startsWith("/") && !path.endsWith("/") &&
                java.util.Arrays.stream(path.split("/", -1)).noneMatch(part ->
                        part.isEmpty() || part.equals(".") || part.equals(".."));
    }

    private static String approved(String value, int limit) {
        if (!(value.startsWith("com.ctux.") || value.startsWith("appeng.") ||
                value.startsWith("net.minecraft.") || value.startsWith("net.minecraftforge.") ||
                value.startsWith("net.neoforged.") || value.startsWith("net.fabricmc.") ||
                value.startsWith("java.") || value.startsWith("org.spongepowered.")))
            return "third_party";
        if (!value.matches("[A-Za-z0-9_.$]+")) return "invalid_frame";
        return value.substring(0, Math.min(value.length(), limit));
    }

    private static boolean approvedValue(String value, int limit) {
        return value != null && value.length() <= limit &&
                (value.equals("third_party") || value.equals("invalid_frame") ||
                        value.equals(approved(value, limit)));
    }
}
