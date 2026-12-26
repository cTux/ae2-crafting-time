package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.AbstractCollection;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;

class SplitSettingsConcurrencyTest {
    private static SplitSettingsRegistry.Entry setting(String key) {
        return new SplitSettingsRegistry.Entry("fixture:" + key, "fixture:diagnostics",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.BOOLEAN,
                "true", 1000, 0, 0);
    }

    @Test void registrationIsAtomicForConcurrentReadersAndReturnedViewsAreSnapshots() throws Exception {
        var registry = new SplitSettingsRegistry();
        var first = setting("first");
        var second = setting("second");
        var stagedFirst = new CountDownLatch(1);
        var releaseSecond = new CountDownLatch(1);
        var batch = new AbstractCollection<SplitSettingsRegistry.Entry>() {
            @Override public int size() { return 2; }
            @Override public Iterator<SplitSettingsRegistry.Entry> iterator() {
                return new Iterator<>() {
                    private int index;
                    @Override public boolean hasNext() { return index < 2; }
                    @Override public SplitSettingsRegistry.Entry next() {
                        if (index == 1) {
                            stagedFirst.countDown();
                            try { assertTrue(releaseSecond.await(5, TimeUnit.SECONDS)); }
                            catch (InterruptedException error) {
                                Thread.currentThread().interrupt();
                                throw new AssertionError(error);
                            }
                        }
                        return index++ == 0 ? first : second;
                    }
                };
            }
        };
        var executor = Executors.newFixedThreadPool(2);
        try {
            var writer = executor.submit(() -> registry.registerAll(batch));
            assertTrue(stagedFirst.await(5, TimeUnit.SECONDS));
            var readerStarted = new CountDownLatch(1);
            var reader = executor.submit(() -> {
                readerStarted.countDown();
                return registry.visible(Set.of("fixture"), SplitSettingsRegistry.Scope.CLIENT);
            });
            assertTrue(readerStarted.await(5, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> reader.get(100, TimeUnit.MILLISECONDS));
            releaseSecond.countDown();
            writer.get(5, TimeUnit.SECONDS);
            var snapshot = reader.get(5, TimeUnit.SECONDS);
            assertEquals(List.of(first, second), snapshot);
            assertThrows(UnsupportedOperationException.class, () -> snapshot.add(setting("third")));
            registry.register(setting("third"));
            assertEquals(2, snapshot.size());
            assertEquals(3, registry.visible(Set.of("fixture"), SplitSettingsRegistry.Scope.CLIENT).size());
            assertEquals(List.of("fixture:diagnostics"),
                    registry.categories(Set.of("fixture"), SplitSettingsRegistry.Scope.CLIENT));
        } finally {
            releaseSecond.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test void failedBatchLeavesNoPartialOwnerSchema() {
        var registry = new SplitSettingsRegistry();
        var first = setting("first");
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerAll(List.of(first, first)));
        assertTrue(registry.visible(Set.of("fixture"), SplitSettingsRegistry.Scope.CLIENT).isEmpty());
        registry.registerAll(List.of());
        assertTrue(registry.visible(Set.of("fixture"), SplitSettingsRegistry.Scope.CLIENT).isEmpty());
    }
}
