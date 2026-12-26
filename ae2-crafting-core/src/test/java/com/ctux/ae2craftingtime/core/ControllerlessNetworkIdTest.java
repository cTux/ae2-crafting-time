package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ControllerlessNetworkIdTest {
    @Test
    void distinctGridsKeepIndependentIdentitiesAcrossSavesAndJoins() {
        var dirty = new AtomicInteger();
        var first = new ControllerlessNetworkId();
        var other = new ControllerlessNetworkId();
        assertEquals(0, first.save().length);
        var id = first.getOrCreate(dirty::incrementAndGet);
        assertEquals(id, first.getOrCreate(dirty::incrementAndGet));
        assertEquals(1, dirty.get());
        assertNotEquals(id, other.getOrCreate(dirty::incrementAndGet));
        var restored = new ControllerlessNetworkId();
        restored.restore(first.save());
        restored.restore(other.save());
        assertEquals(id, restored.getOrCreate(() -> fail("restored grid already has an ID")));
        assertArrayEquals(first.save(), restored.save());
    }

    @Test
    void invalidSavedDataCannotClaimTheFallbackIdentity() {
        var grid = new ControllerlessNetworkId();
        grid.restore(new byte[17]);
        grid.restore(new byte[16]);
        var wrongVariant = new byte[16];
        wrongVariant[6] = 0x40;
        grid.restore(wrongVariant);
        assertEquals(0, grid.save().length);
        assertTrue(grid.getOrCreate(() -> {}).startsWith("grid:"));
    }
}
