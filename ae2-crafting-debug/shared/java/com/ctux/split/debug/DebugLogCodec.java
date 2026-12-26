package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import java.time.Instant;
import java.util.List;

/** JSON for the fixed typed event schema; no arbitrary values enter the writer. */
public final class DebugLogCodec {
    public static final int MAX_RECORD_BYTES = 2048;
    private DebugLogCodec() { }

    public static String encode(DebugEvent event, String process, String session,
            long sequence, Instant at) {
        return encode(new DebugHistory.Entry(0, event, null), process, session, sequence, at, null);
    }

    static String encode(DebugHistory.Entry entry, String process, String session,
            long sequence, Instant at, List<DebugHistory.Entry> actions) {
        var event = entry.event();
        if (!token(process) || !token(session) || sequence < 1 || at == null)
            throw new IllegalArgumentException("invalid Debug session identity");
        var result = new StringBuilder(320);
        result.append("{\"schema\":1,\"timestamp\":\"").append(at)
                .append("\",\"process\":\"").append(process)
                .append("\",\"session\":\"").append(session)
                .append("\",\"sequence\":").append(sequence)
                .append(",\"module\":\"").append(event.module().name().toLowerCase(java.util.Locale.ROOT))
                .append("\",\"side\":\"").append(event.side().name().toLowerCase(java.util.Locale.ROOT))
                .append("\",\"event\":\"").append(event.kind().name().toLowerCase(java.util.Locale.ROOT))
                .append("\",\"outcome\":\"").append(event.outcome().name().toLowerCase(java.util.Locale.ROOT))
                .append('"');
        field(result, "correlation", event.correlation());
        field(result, "resource", event.resource());
        if (event.count() > 0) result.append(",\"count\":").append(event.count());
        var step = entry.step();
        if (step != null) {
            field(result, "action", step.action().name().toLowerCase(java.util.Locale.ROOT));
            if (step.screen() != null) field(result, "screen", step.screen().name().toLowerCase(java.util.Locale.ROOT));
            if (step.feature() != null) field(result, "feature", step.feature().key());
            if (step.quantity() > 0) result.append(",\"quantity\":").append(step.quantity());
        }
        if (actions != null) {
            field(result, "likelyOrigin", DebugHistory.exceptionOrigin(event.frames()));
            field(result, "recentActions", DebugHistory.actions(actions, entry.at(), 1000));
        }
        field(result, "failureType", event.failureType());
        if (!event.frames().isEmpty()) {
            result.append(",\"frames\":[");
            for (int i = 0; i < event.frames().size(); i++) {
                if (i > 0) result.append(',');
                result.append('"').append(event.frames().get(i)).append('"');
            }
            result.append(']');
        }
        result.append("}\n");
        if (result.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_RECORD_BYTES)
            throw new IllegalArgumentException("Debug record exceeds bound");
        return result.toString();
    }

    private static void field(StringBuilder result, String name, String value) {
        if (value != null) result.append(",\"").append(name).append("\":\"").append(value).append('"');
    }

    public static boolean token(String value) { return value != null && value.matches("[a-f0-9]{32}"); }
}
