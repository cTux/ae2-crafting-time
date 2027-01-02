package com.ctux.ae2craftingtime.forge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import appeng.api.stacks.AEKey;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProviderPlateState;
import com.ctux.ae2craftingtime.core.TtcAccuracyTracker;
import com.ctux.ae2craftingtime.mc1201.CorePresentationSink;
import com.ctux.ae2craftingtime.mc1201.DelayedNotificationServer;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SuspensionScopeTest {
    @Test
    @SuppressWarnings("unchecked")
    void pausedJobDropsOnlyItsOwnWarningAndAccuracySample() throws ReflectiveOperationException {
        var ownership = ServerOptionsRuntime.class.getDeclaredField("coreOwnership");
        ownership.setAccessible(true);
        var previous = ServerOptionsRuntime.coreOwnership();
        var delivery = CorePresentationSink.class.getDeclaredField("delivery");
        delivery.setAccessible(true);
        var previousSink = (CorePresentationSink.Delivery) delivery.get(null);
        ServerOptionsRuntime.enableCoreOwnership();
        var key = new ProfileKey("suspension-test", "minecraft:iron_ingot");
        var paused = new Object();
        var other = new Object();
        try {
            DelayedNotificationServer.installAsLegacySink();
            var sessionField = ProfilerBridge.class.getDeclaredField("session");
            sessionField.setAccessible(true);
            var session = sessionField.get(null);
            var tracker = session.getClass().getDeclaredField("accuracy");
            tracker.setAccessible(true);
            var accuracy = (TtcAccuracyTracker) tracker.get(session);
            var field = DelayedNotificationServer.class.getDeclaredField("PLATES");
            field.setAccessible(true);
            var plates = (ProviderPlateState<BlockPos, AEKey>) field.get(null);
            var recipient =
                    new ProviderPlateState.Recipient(UUID.randomUUID(), key, "minecraft:overworld");
            var shared = new BlockPos(4, 80, 0);
            var exclusive = new BlockPos(8, 80, 0);
            accuracy.start(key, paused, 10, 1, 1, 0, 0);
            accuracy.start(key, other, 5, 1, 1, 0, 0);
            plates.update(
                    paused,
                    Map.of(
                            recipient,
                            new ProviderPlateState.Contribution<>(
                                    List.of(exclusive, shared), null)));
            plates.update(
                    other,
                    Map.of(
                            recipient,
                            new ProviderPlateState.Contribution<>(List.of(shared), null)));
            var both = plates.pending().get(0);
            assertEquals(2, both.plate().positions().size());
            plates.delivered(both);

            ProfilerBridge.setSuspended(paused, true, 20, null);
            var remaining = plates.pending().get(0);
            assertEquals(List.of(shared), remaining.plate().positions());
            plates.delivered(remaining);
            ProfilerBridge.finishJob(other, true, 100, 5_000_000_000L);
            var cleared = plates.pending().get(0);
            assertNull(cleared.plate());
            plates.delivered(cleared);
            assertTrue(ProfilerBridge.isSuspended(paused));
            var sample = ProfilerBridge.accuracy(key).orElseThrow();
            assertEquals(1, sample.sampleCount());
            assertEquals(5, sample.lastPredictedSeconds());

            ProfilerBridge.setSuspended(paused, false, 120, null);
            ProfilerBridge.finishJob(paused, true, 220, 11_000_000_000L);
            assertEquals(sample, ProfilerBridge.accuracy(key).orElseThrow());
            assertTrue(plates.pending().isEmpty());
            accuracy.clear(key);
        } finally {
            DelayedNotificationServer.clearAll();
            CorePresentationSink.install(previousSink);
            ownership.setBoolean(null, previous);
        }
    }
}
