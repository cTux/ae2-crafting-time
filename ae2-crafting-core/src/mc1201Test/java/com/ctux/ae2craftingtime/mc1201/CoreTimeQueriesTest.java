package com.ctux.ae2craftingtime.mc1201;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CoreTimeQueriesTest {
    @Test void unlistedNativeCpuOnlyInvalidatesCachedRows() {
        var empty = CoreTimeQueries.Rows.unlistedCpu();
        assertTrue(empty.entries().isEmpty());
        assertTrue(empty.amounts().isEmpty());
        assertTrue(empty.waiting().isEmpty());
        assertTrue(empty.reasons().isEmpty());
        assertTrue(empty.chance().isEmpty());
        assertTrue(empty.remaining().isEmpty());
        assertFalse(empty.selectedCpuListed());
        assertFalse(StatsRequestHandler.shouldNotify(new Object(), empty));

        var listed = new CoreTimeQueries.Rows(java.util.List.of(), Map.of(), Map.of(), Map.of(), Map.of(),
                Optional.empty(), true);
        assertTrue(StatsRequestHandler.shouldNotify(new Object(), listed));
        assertFalse(StatsRequestHandler.shouldNotify(null, listed));
    }
}
