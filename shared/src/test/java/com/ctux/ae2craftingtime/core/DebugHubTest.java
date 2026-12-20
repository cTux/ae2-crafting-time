package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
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
}
