package com.ctux.ae2craftingtime.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ctux.ae2craftingtime.core.IssueHistory.*;

class IssueHistoryTest {
    private final IssueHistory history = new IssueHistory();
    private final Object cpu = new Object();
    private final Fault fault = new Fault("glass", "NO_TARGET");

    private void poll(Object scope, long tick, Fault... faults) {
        history.poll(scope, tick, List.of(faults), f -> new Detail(f.output(), "world", List.of(tick)));
    }

    @Test void scrollByRowAndClampAfterFiltering() {
        assertTrue(history.window(Filter.ALL, 99).rows().isEmpty());
        for (int tick = 1; tick <= 100; tick++) poll(new Object(), tick, fault);
        assertEquals(100, history.window(Filter.ALL, -1).rows().get(0).tick());
        assertEquals(99, history.window(Filter.ACTIVE, 1).rows().get(0).tick());
        var end = history.window(Filter.ALL, 200);
        assertEquals(90, end.index());
        assertEquals(1, end.rows().get(9).tick());
        assertEquals(0, history.window(Filter.RESOLVED, 90).index());
    }

    @Test void lateArrivalsKeepEveryTabNewestFirst() {
        poll(cpu, 30, fault);
        poll(new Object(), 10, fault);
        var other = new Object();
        poll(other, 20, fault);
        history.finish(other);
        history.finish(cpu);
        poll(new Object(), 25, fault);
        assertEquals(List.of(30L, 25L, 20L, 10L), history.page(Filter.ALL, 0).rows().stream().map(Entry::tick).toList());
        assertEquals(List.of(25L, 10L), history.page(Filter.ACTIVE, 0).rows().stream().map(Entry::tick).toList());
        assertEquals(List.of(30L, 20L), history.page(Filter.RESOLVED, 0).rows().stream().map(Entry::tick).toList());
    }

    @Test void continuousAndConcurrent() {
        poll(cpu, 0);
        poll(cpu, 1, fault);
        var first = history.snapshot().get(0);
        poll(cpu, 2, fault);
        assertEquals(List.of(first), history.snapshot());
        var other = new Object();
        poll(other, 3, fault);
        assertEquals(2, history.page(Filter.ACTIVE, 0).total());
        poll(cpu, 4);
        assertEquals(first.id(), history.page(Filter.RESOLVED, 0).rows().get(0).id());
        assertEquals(1, history.page(Filter.ACTIVE, 0).total());
        poll(cpu, 5, fault);
        assertEquals(3, history.snapshot().size());
        history.finish(cpu);
        history.finish(cpu);
        assertEquals(2, history.page(Filter.RESOLVED, 0).total());
    }

    @Test void onlyTheClickingViewerReceivesValidatedPositions() {
        history.poll(cpu, 1, List.of(fault), f -> new Detail("Glass", "world", List.of(1L, 2L)));
        history.finish(cpu);
        var id = history.snapshot().get(0).id();
        var viewers = List.of("Alex", "Sam");
        var packets = new HashMap<String, Target>();
        assertFalse(history.locate(viewers.get(0), UUID.randomUUID(), "world", p -> true, packets::put));
        assertFalse(history.locate(viewers.get(0), id, "nether", p -> true, packets::put));
        assertFalse(history.locate(viewers.get(0), id, "world", p -> false, packets::put));
        assertTrue(packets.isEmpty());
        assertTrue(history.locate(viewers.get(1), id, "world", p -> p == 2L, packets::put));
        assertEquals(Map.of("Sam", new Target("glass", "world", List.of(2L))), packets);
    }

    @Test void pagesAndEviction() {
        assertEquals(0, history.page(Filter.ALL, 10).index());
        poll(cpu, 1, fault);
        for (int i = 2; i <= 101; ++i) {
            poll(new Object(), i, fault);
            assertEquals(Math.min(i, 100), history.page(Filter.ALL, 0).total());
            assertEquals(Math.min(i, 10), history.page(Filter.ALL, 0).rows().size());
        }
        poll(cpu, 102, fault);
        history.finish(cpu);
        assertEquals(101, history.page(Filter.ALL, -1).rows().get(0).tick());
        var last = history.page(Filter.ACTIVE, Integer.MAX_VALUE);
        assertEquals(9, last.index());
        assertEquals(2, last.rows().get(9).tick());
        assertTrue(history.page(Filter.RESOLVED, 0).rows().isEmpty());
        var copy = new IssueHistory();
        copy.restore(history.snapshot());
        copy.restore(history.snapshot());
        assertEquals(100, copy.page(Filter.RESOLVED, 0).total());
        assertEquals(101, copy.snapshot().get(0).tick());
        poll(cpu, 103, fault);
        copy.restore(history.snapshot());
        assertEquals(103, copy.snapshot().get(0).tick());
        assertEquals(100, copy.snapshot().size());
    }
}
