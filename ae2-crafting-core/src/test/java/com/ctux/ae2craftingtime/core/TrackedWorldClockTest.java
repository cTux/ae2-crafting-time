package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrackedWorldClockTest {
    private static final class World {
        long tick;
        World(long tick) { this.tick = tick; }
        long gameTime() { return tick; }
    }

    @Test
    void retainsWorldThroughDetachButRejectsMissingAndOldServerContexts() {
        var clock = new TrackedWorldClock<World>();
        var server = new Object();
        var world = new World(1_000_000);
        assertTrue(clock.now(server, World::gameTime).isEmpty());
        clock.bind(world, null);
        assertTrue(clock.now(server, World::gameTime).isEmpty());
        clock.bind(world, server);
        assertEquals(1_000_000, clock.now(server, World::gameTime).orElseThrow());
        world.tick += 20; // The grid detached, but the owning world is still ticking.
        assertEquals(1_000_020, clock.now(server, World::gameTime).orElseThrow());
        assertTrue(clock.now(new Object(), World::gameTime).isEmpty());
        assertTrue(clock.now(server, World::gameTime).isEmpty());
        clock.bind(null, server);
        assertTrue(clock.now(server, World::gameTime).isEmpty());
        clock.bind(world, server);
        clock.clear();
        assertTrue(clock.now(server, World::gameTime).isEmpty());
    }
}
