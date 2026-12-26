package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DebugHubTest {
    @Test void constructorIsInaccessibleToNormalCallers() throws Exception {
        var constructor = DebugHub.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertNotNull(constructor.newInstance());
    }
    @AfterEach void clear() {
        DebugHub.close(DebugEvent.Side.SERVER);
        DebugHub.close(DebugEvent.Side.CLIENT);
    }

    @Test void absentSinkSkipsSupplierAndJobIdentity() {
        var calls = new AtomicInteger();
        DebugHub.emit(DebugEvent.Side.SERVER, () -> { calls.incrementAndGet(); throw new AssertionError(); });
        assertEquals(0, calls.get());
        assertNull(DebugHub.beginJob(new Object()));
        assertNull(DebugHub.beginJob(null));
        assertEquals(0, DebugHub.liveJobs());
        assertFalse(DebugHub.firstIntegrationHook("ae2", "dispatch"));
        assertThrows(IllegalArgumentException.class, () -> DebugHub.install(null, ignored -> { }));
        assertThrows(IllegalArgumentException.class, () -> DebugHub.install(DebugEvent.Side.SERVER, null));
        assertThrows(IllegalArgumentException.class, () -> DebugHub.installContextSender(null));
    }

    @Test void boundedJobAndRequestLifecycle() {
        var server = new ArrayList<DebugEvent>();
        var client = new ArrayList<DebugEvent>();
        DebugHub.install(DebugEvent.Side.SERVER, server::add);
        assertTrue(DebugHub.firstIntegrationHook("ae2", "dispatch"));
        assertFalse(DebugHub.firstIntegrationHook("ae2", "dispatch"));
        DebugHub.install(DebugEvent.Side.CLIENT, client::add);
        assertThrows(IllegalArgumentException.class, () -> DebugHub.install(DebugEvent.Side.SERVER, server::add));
        var scope = new Object();
        String token = DebugHub.beginJob(scope);
        assertNotNull(token);
        assertEquals(token, DebugHub.beginJob(scope));
        assertEquals(token, DebugHub.job(scope));
        assertEquals(1, DebugHub.liveJobs());
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.JOB_STARTED, token, null,
                DebugEvent.Outcome.STARTED));
        assertEquals(1, server.size());
        assertTrue(DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.JOB_STARTED));
        var incident = java.util.UUID.randomUUID();
        DebugHub.bindIncident(incident, scope);
        assertEquals(token, DebugHub.incident(incident));
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.MONITOR, DebugEvent.Kind.MONITOR_HIGHLIGHT,
                DebugHub.incident(incident), "ae2issuesmonitor:highlight", DebugEvent.Outcome.ACCEPTED));
        assertTrue(DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.MONITOR_HIGHLIGHT));
        DebugHub.endIncident(incident);
        assertNull(DebugHub.incident(incident));
        var sends = new AtomicInteger();
        DebugHub.installContextSender((player, sent, session, sequence) -> {
            assertEquals(token, sent);
            assertEquals(1, session);
            assertEquals(2, sequence);
            sends.incrementAndGet();
        });
        DebugHub.sendContext(new Object(), scope, 1, 2);
        assertEquals(1, sends.get());
        DebugHub.sendContext(null, scope, 1, 2);
        DebugHub.sendContext(new Object(), new Object(), 1, 2);
        DebugHub.sendContext(new Object(), scope, 0, 2);
        DebugHub.sendContext(new Object(), scope, 1, 0);
        assertEquals(1, sends.get());
        var connection = new Object();
        DebugHub.receiveContext(connection, token, 1, 2);
        assertEquals(token, DebugHub.consumeContext(connection, 1, 2));
        assertEquals(token, DebugHub.lastConsumedToken());
        DebugHub.displayDecision(token, "minecraft:smooth_stone", DebugEvent.Outcome.STALLED);
        DebugHub.displayDecision(token, "minecraft:smooth_stone", DebugEvent.Outcome.STALLED);
        assertTrue(DebugHub.observed(DebugEvent.Side.CLIENT, token, DebugEvent.Kind.DISPLAY));
        assertEquals(1, client.size());
        assertEquals(1, DebugHub.consumedContexts());
        assertNull(DebugHub.consumeContext(connection, 1, 2));
        assertNull(DebugHub.currentClientToken());
        DebugHub.displayDecision(token, "minecraft:stone", DebugEvent.Outcome.AVAILABLE);
        assertEquals(1, client.size());
        DebugHub.receiveContext(connection, token, 1, 2);
        assertNull(DebugHub.consumeContext(new Object(), 1, 2));
        DebugHub.receiveContext(null, token, 1, 2);
        DebugHub.receiveContext(connection, "bad", 1, 2);
        DebugHub.receiveContext(connection, token, 0, 2);
        DebugHub.receiveContext(connection, token, 1, 0);
        for (int i = 1; i <= 65; i++) DebugHub.receiveContext(connection, token, 7, i);
        assertNull(DebugHub.consumeContext(connection, 7, 1));
        assertEquals(token, DebugHub.consumeContext(connection, 7, 65));
        assertEquals(token, DebugHub.endJob(scope));
        assertNull(DebugHub.endJob(scope));
        assertEquals(0, DebugHub.liveJobs());
        DebugHub.close(DebugEvent.Side.CLIENT);
        assertEquals(0, DebugHub.consumedContexts());
        assertNull(DebugHub.lastConsumedToken());
        assertFalse(DebugHub.observed(DebugEvent.Side.CLIENT, token, DebugEvent.Kind.DISPLAY));
        assertNull(DebugHub.consumeContext(connection, 1, 2));
        DebugHub.close(DebugEvent.Side.SERVER);
        assertNull(DebugHub.beginJob(scope));
    }

    @Test void capacityAndFailureIsolation() {
        DebugHub.install(DebugEvent.Side.SERVER, event -> { throw new IllegalStateException("diagnostic sink"); });
        long before = DebugHub.sinkFailures();
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null,
                DebugEvent.Outcome.STARTED));
        assertEquals(before + 1, DebugHub.sinkFailures());
        var scopes = new ArrayList<Object>();
        for (int i = 0; i < 1024; i++) {
            var scope = new Object(); scopes.add(scope);
            assertNotNull(DebugHub.beginJob(scope));
        }
        assertNull(DebugHub.beginJob(new Object()));
        assertEquals(1024, DebugHub.liveJobs());
        DebugHub.installContextSender((player, token, session, sequence) -> {
            throw new IllegalArgumentException("diagnostic transport");
        });
        DebugHub.sendContext(new Object(), scopes.get(0), 1, 1);
        assertEquals(before + 2, DebugHub.sinkFailures());
        DebugHub.close(DebugEvent.Side.SERVER);
        assertEquals(0, DebugHub.liveJobs());
    }

    @Test void expiredJobAndIncidentAreRemovedBeforeReuse() throws Exception {
        DebugHub.install(DebugEvent.Side.SERVER, event -> { });
        var scope = new Object();
        String token = DebugHub.beginJob(scope);
        var incident = UUID.randomUUID();
        DebugHub.bindIncident(incident, scope);
        assertEquals(token, DebugHub.incident(incident));
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.JOB_STARTED, token, null,
                DebugEvent.Outcome.STARTED));
        assertTrue(DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.JOB_STARTED));
        var field = DebugHub.class.getDeclaredField("JOBS");
        field.setAccessible(true);
        @SuppressWarnings("unchecked") var jobs = (Map<Object, Object>) field.get(null);
        var constructor = Class.forName(DebugHub.class.getName() + "$Job")
                .getDeclaredConstructor(String.class, long.class);
        constructor.setAccessible(true);
        jobs.put(scope, constructor.newInstance(token, 0L));
        assertNull(DebugHub.job(scope));
        assertNull(DebugHub.incident(incident));
        assertFalse(DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.JOB_STARTED));

        var second = new Object();
        String secondToken = DebugHub.beginJob(second);
        var secondIncident = UUID.randomUUID();
        DebugHub.bindIncident(secondIncident, second);
        jobs.put(second, constructor.newInstance(secondToken, 0L));
        assertNotNull(DebugHub.beginJob(new Object()));
        assertNull(DebugHub.incident(secondIncident));
        assertFalse(DebugHub.observed(DebugEvent.Side.SERVER, secondToken, DebugEvent.Kind.JOB_STARTED));
    }

    @Test void hookAndIncidentMapsStopAtTheirCaps() {
        DebugHub.install(DebugEvent.Side.SERVER, event -> { });
        for (int i = 0; i < 128; i++) assertTrue(DebugHub.firstIntegrationHook("addon", "hook" + i));
        assertFalse(DebugHub.firstIntegrationHook("addon", "overflow"));
        var scope = new Object();
        DebugHub.beginJob(scope);
        for (int i = 0; i < 1024; i++) DebugHub.bindIncident(new UUID(0, i), scope);
        var overflow = UUID.randomUUID();
        DebugHub.bindIncident(overflow, scope);
        assertNull(DebugHub.incident(overflow));
        DebugHub.bindIncident(null, scope);
        DebugHub.bindIncident(UUID.randomUUID(), new Object());
    }

    @Test void requestValidationExpiryAndDisplayRetention() throws Exception {
        var client = new ArrayList<DebugEvent>();
        DebugHub.install(DebugEvent.Side.CLIENT, client::add);
        String token = "0123456789abcdef0123456789abcdef";
        var connection = new Object();
        DebugHub.receiveContext(connection, null, 1, 1);
        DebugHub.receiveContext(connection, token.toUpperCase(), 1, 1);
        DebugHub.receiveContext(connection, token, 1, 1);
        assertNull(DebugHub.consumeContext(connection, 2, 1));
        assertNull(DebugHub.consumeContext(connection, 1, 2));
        assertNull(DebugHub.consumeContext(null, 1, 1));
        assertEquals(token, DebugHub.consumeContext(connection, 1, 1));
        DebugHub.displayDecision(null, "minecraft:stone", DebugEvent.Outcome.AVAILABLE);
        DebugHub.displayDecision(token, "invalid", DebugEvent.Outcome.AVAILABLE);
        DebugHub.displayDecision(token, "minecraft:stone", null);
        assertTrue(client.isEmpty());
        for (int i = 0; i <= 128; i++) {
            DebugHub.displayDecision(token, "minecraft:stone" + i, DebugEvent.Outcome.AVAILABLE);
        }
        assertEquals(129, client.size());
        DebugHub.displayDecision(token, "minecraft:stone128", DebugEvent.Outcome.AVAILABLE);
        assertEquals(129, client.size());

        var field = DebugHub.class.getDeclaredField("CLIENT_REQUESTS");
        field.setAccessible(true);
        @SuppressWarnings("unchecked") var requests = (Map<Object, String>) field.get(null);
        var constructor = Class.forName(DebugHub.class.getName() + "$Request")
                .getDeclaredConstructor(Object.class, long.class, long.class, long.class);
        constructor.setAccessible(true);
        requests.put(constructor.newInstance(connection, 4L, 4L, 0L), token);
        assertNull(DebugHub.consumeContext(connection, 4, 4));
        DebugHub.receiveContext(connection, token, 5, 5);
        assertEquals(1, requests.size());
        assertEquals(token, DebugHub.consumeContext(connection, 5, 5));
        DebugHub.close(DebugEvent.Side.CLIENT);
        DebugHub.receiveContext(connection, token, 6, 6);
        DebugHub.displayDecision(token, "minecraft:stone", DebugEvent.Outcome.AVAILABLE);
        assertEquals(129, client.size());
    }

    @Test void absentContextAndObservedKindDoNotProduceFalseWitnesses() {
        DebugHub.install(DebugEvent.Side.SERVER, event -> { });
        assertNull(DebugHub.beginJob(null));
        assertThrows(IllegalArgumentException.class, () -> DebugHub.installContextSender(null));
        var scope = new Object();
        String token = DebugHub.beginJob(scope);
        assertFalse(DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.JOB_FINISHED));
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.JOB_STARTED,
                "ffffffffffffffffffffffffffffffff", null, DebugEvent.Outcome.STARTED));
        assertFalse(DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.JOB_STARTED));
        DebugHub.sendContext(new Object(), scope, 1, 1);
        assertEquals(token, DebugHub.job(scope));
        DebugHub.installContextSender((player, sent, session, sequence) -> { });
        DebugHub.close(DebugEvent.Side.SERVER);
        assertThrows(IllegalArgumentException.class,
                () -> DebugHub.installContextSender((player, sent, session, sequence) -> { }));
    }

    @Test void clientCorrelationRetentionAndFailureCountersAreBounded() throws Exception {
        DebugHub.install(DebugEvent.Side.SERVER, event -> { throw new IllegalStateException(); });
        DebugHub.install(DebugEvent.Side.CLIENT, event -> { });
        var failureField = DebugHub.class.getDeclaredField("sinkFailures");
        failureField.setAccessible(true);
        long failuresBefore = failureField.getLong(null);
        failureField.setLong(null, 1_000_000L);
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null, DebugEvent.Outcome.STARTED));
        assertEquals(1_000_000L, DebugHub.sinkFailures());
        var scope = new Object();
        String serverToken = DebugHub.beginJob(scope);
        DebugHub.installContextSender((player, token, session, sequence) -> {
            throw new IllegalStateException();
        });
        DebugHub.sendContext(new Object(), scope, 1, 1);
        assertEquals(1_000_000L, DebugHub.sinkFailures());
        var connection = new Object();
        var consumedField = DebugHub.class.getDeclaredField("consumedContexts");
        consumedField.setAccessible(true);
        consumedField.setLong(null, 1_000_000L);
        for (int i = 0; i <= 64; i++) {
            String token = String.format("%032x", i);
            DebugHub.receiveContext(connection, token, 10, i + 1);
            assertEquals(token, DebugHub.consumeContext(connection, 10, i + 1));
            if (i == 0) {
                DebugHub.displayDecision(token, "minecraft:stone", DebugEvent.Outcome.AVAILABLE);
                assertTrue(DebugHub.observed(DebugEvent.Side.CLIENT, token, DebugEvent.Kind.DISPLAY));
            }
        }
        assertEquals(1_000_000L, DebugHub.consumedContexts());
        assertFalse(DebugHub.observed(DebugEvent.Side.CLIENT, String.format("%032x", 0),
                DebugEvent.Kind.DISPLAY));
        assertNotNull(serverToken);
        failureField.setLong(null, failuresBefore);
    }
}
