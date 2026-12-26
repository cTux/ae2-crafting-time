package com.ctux.ae2craftingtime.core;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.EnumSet;
import java.util.function.Supplier;

/** Optional Core-owned reporting boundary. Suppliers never run without Debug. */
public final class DebugHub {
    public interface Sink { void accept(DebugEvent event); }
    public interface ContextSender { void send(Object player, String token, long requestSession, long requestSequence); }
    private static final Map<DebugEvent.Side, Sink> SINKS = new java.util.EnumMap<>(DebugEvent.Side.class);
    private static final IdentityHashMap<Object, Job> JOBS = new IdentityHashMap<>();
    private static final Map<UUID, String> INCIDENTS = new java.util.HashMap<>();
    private static final Map<String, EnumSet<DebugEvent.Kind>> OBSERVED = new java.util.HashMap<>();
    private static final Map<String, EnumSet<DebugEvent.Kind>> CLIENT_OBSERVED = new java.util.LinkedHashMap<>();
    private static final java.util.Set<String> INTEGRATION_HOOKS = new java.util.HashSet<>();
    private static final int MAX_JOBS = 1024;
    private static final long JOB_TTL = java.util.concurrent.TimeUnit.HOURS.toNanos(6);
    private static final java.util.LinkedHashMap<Request, String> CLIENT_REQUESTS = new java.util.LinkedHashMap<>();
    private static final java.util.LinkedHashSet<String> CLIENT_DISPLAYS = new java.util.LinkedHashSet<>();
    private static ContextSender contextSender;
    private static long sinkFailures;
    private static long consumedContexts;
    private static String lastConsumedToken;
    private static String currentClientToken;

    private DebugHub() { }

    public static synchronized void install(DebugEvent.Side side, Sink sink) {
        if (side == null || sink == null || SINKS.containsKey(side))
            throw new IllegalArgumentException("one sink per logical side");
        SINKS.put(side, sink);
    }

    public static synchronized void close(DebugEvent.Side side) {
        SINKS.remove(side);
        if (side == DebugEvent.Side.SERVER) {
            JOBS.clear(); INCIDENTS.clear(); OBSERVED.clear(); INTEGRATION_HOOKS.clear(); contextSender = null;
        } else {
            CLIENT_REQUESTS.clear(); CLIENT_DISPLAYS.clear(); CLIENT_OBSERVED.clear();
            consumedContexts = 0; lastConsumedToken = null; currentClientToken = null;
        }
    }

    public static synchronized boolean enabled(DebugEvent.Side side) { return SINKS.containsKey(side); }

    /** Hook observations are transitions, not a second per-dispatch trace. */
    public static synchronized boolean firstIntegrationHook(String id, String capability) {
        return enabled(DebugEvent.Side.SERVER) && INTEGRATION_HOOKS.size() < 128 &&
                INTEGRATION_HOOKS.add(id + "/" + capability);
    }

    public static void emit(DebugEvent.Side side, Supplier<DebugEvent> fields) {
        Sink sink;
        synchronized (DebugHub.class) { sink = SINKS.get(side); }
        if (sink == null) return;
        try {
            var event = fields.get();
            sink.accept(event);
            if (event.correlation() != null) {
                synchronized (DebugHub.class) {
                    var kinds = (side == DebugEvent.Side.SERVER ? OBSERVED : CLIENT_OBSERVED)
                            .get(event.correlation());
                    if (kinds != null) kinds.add(event.kind());
                }
            }
        }
        catch (RuntimeException ignored) {
            synchronized (DebugHub.class) { sinkFailures = Math.min(1_000_000L, sinkFailures + 1); }
        }
    }

    public static synchronized String beginJob(Object scope) {
        if (!enabled(DebugEvent.Side.SERVER) || scope == null) return null;
        long now = System.nanoTime();
        var expired = JOBS.values().stream().filter(job -> job.expiresAt() < now)
                .map(Job::token).toList();
        JOBS.values().removeIf(job -> job.expiresAt() < now);
        expired.forEach(OBSERVED::remove);
        INCIDENTS.values().removeIf(expired::contains);
        var existing = JOBS.get(scope);
        if (existing != null) return existing.token();
        if (JOBS.size() >= MAX_JOBS) return null;
        var token = UUID.randomUUID().toString().replace("-", "");
        JOBS.put(scope, new Job(token, now + JOB_TTL));
        OBSERVED.put(token, EnumSet.noneOf(DebugEvent.Kind.class));
        return token;
    }

    private record Job(String token, long expiresAt) { }

    public static synchronized String job(Object scope) {
        var value = JOBS.get(scope);
        if (value == null) return null;
        if (value.expiresAt() < System.nanoTime()) {
            JOBS.remove(scope); OBSERVED.remove(value.token());
            INCIDENTS.values().removeIf(value.token()::equals);
            return null;
        }
        return value.token();
    }
    public static synchronized String endJob(Object scope) {
        var value = JOBS.remove(scope);
        if (value != null) {
            OBSERVED.remove(value.token());
            INCIDENTS.values().removeIf(value.token()::equals);
        }
        return value == null ? null : value.token();
    }
    public static synchronized void bindIncident(UUID incidentId, Object scope) {
        String token = job(scope);
        if (incidentId != null && token != null && INCIDENTS.size() < MAX_JOBS)
            INCIDENTS.put(incidentId, token);
    }
    public static synchronized String incident(UUID incidentId) { return INCIDENTS.get(incidentId); }
    public static synchronized void endIncident(UUID incidentId) { INCIDENTS.remove(incidentId); }
    /** Bounded transition witness for the native test driver; no raw event payload is retained. */
    public static synchronized boolean observed(DebugEvent.Side side, String token, DebugEvent.Kind kind) {
        var kinds = (side == DebugEvent.Side.SERVER ? OBSERVED : CLIENT_OBSERVED).get(token);
        return kinds != null && kinds.contains(kind);
    }
    public static synchronized long sinkFailures() { return sinkFailures; }
    public static synchronized int liveJobs() { return JOBS.size(); }

    public static synchronized void installContextSender(ContextSender sender) {
        if (sender == null || !enabled(DebugEvent.Side.SERVER)) throw new IllegalArgumentException("no server sink");
        contextSender = sender;
    }

    /** Called only after Time validates the player's current native menu and job. */
    public static void sendContext(Object player, Object scope, long requestSession, long requestSequence) {
        ContextSender sender;
        String token;
        synchronized (DebugHub.class) {
            sender = contextSender;
            token = job(scope);
        }
        if (sender == null || token == null || player == null || requestSession <= 0 || requestSequence <= 0) return;
        try { sender.send(player, token, requestSession, requestSequence); }
        catch (RuntimeException ignored) {
            synchronized (DebugHub.class) { sinkFailures = Math.min(1_000_000L, sinkFailures + 1); }
        }
    }

    private record Request(Object connection, long session, long sequence, long expiresAt) { }

    /** Only Debug's negotiated packet receiver may invoke this with its active play connection. */
    public static synchronized void receiveContext(Object connection, String token,
            long session, long sequence) {
        if (!enabled(DebugEvent.Side.CLIENT) || connection == null || token == null ||
                !token.matches("[a-f0-9]{32}") || session <= 0 || sequence <= 0) return;
        long now = System.nanoTime();
        CLIENT_REQUESTS.keySet().removeIf(key -> key.expiresAt() < now);
        if (CLIENT_REQUESTS.size() >= 64) CLIENT_REQUESTS.remove(CLIENT_REQUESTS.keySet().iterator().next());
        CLIENT_REQUESTS.put(new Request(connection, session, sequence,
                now + java.util.concurrent.TimeUnit.SECONDS.toNanos(10)), token);
    }

    public static synchronized String consumeContext(Object connection, long session, long sequence) {
        currentClientToken = null;
        if (connection == null || !enabled(DebugEvent.Side.CLIENT)) return null;
        long now = System.nanoTime();
        var request = CLIENT_REQUESTS.keySet().stream().filter(key -> key.connection() == connection &&
                key.session() == session && key.sequence() == sequence && key.expiresAt() >= now)
                .findFirst().orElse(null);
        if (request == null) return null;
        consumedContexts = Math.min(1_000_000L, consumedContexts + 1);
        lastConsumedToken = CLIENT_REQUESTS.remove(request);
        currentClientToken = lastConsumedToken;
        if (!CLIENT_OBSERVED.containsKey(lastConsumedToken) && CLIENT_OBSERVED.size() >= 64)
            CLIENT_OBSERVED.remove(CLIENT_OBSERVED.keySet().iterator().next());
        CLIENT_OBSERVED.putIfAbsent(lastConsumedToken, EnumSet.noneOf(DebugEvent.Kind.class));
        return lastConsumedToken;
    }
    public static synchronized long consumedContexts() { return consumedContexts; }
    public static synchronized String lastConsumedToken() { return lastConsumedToken; }
    public static synchronized String currentClientToken() { return currentClientToken; }

    /** One visible decision per correlated job, resource and outcome. */
    public static synchronized void displayDecision(String token, String resource, DebugEvent.Outcome outcome) {
        if (!enabled(DebugEvent.Side.CLIENT) || token == null || !token.equals(currentClientToken) ||
                DebugEvent.safeResource(resource) == null || outcome == null) return;
        String key = token + "/" + resource + "/" + outcome.name();
        if (!CLIENT_DISPLAYS.add(key)) return;
        if (CLIENT_DISPLAYS.size() > 128)
            CLIENT_DISPLAYS.remove(CLIENT_DISPLAYS.iterator().next());
        emit(DebugEvent.Side.CLIENT, () -> DebugEvent.of(DebugEvent.Side.CLIENT,
                DebugEvent.Module.TIME, DebugEvent.Kind.DISPLAY, token, resource, outcome));
    }
}
