package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ClientServerConfigCacheTest {
    private final ClientServerConfigCache cache = new ClientServerConfigCache();

    private static CoreSettingsWire.Message snapshot(boolean profiling) {
        return new CoreSettingsWire.Message(
                CoreSettingsWire.Action.SNAPSHOT,
                1,
                false,
                0,
                Map.of("ae2craftingcore:enabled", Boolean.toString(profiling)));
    }

    @Test
    void repeatedFeatureReadsShareOneDecodedConfig() {
        var snapshot = snapshot(true);
        var first = cache.read(snapshot);
        assertTrue(first.features().enabled(OptionFeature.PROFILING));
        assertSame(first, cache.read(snapshot));
    }

    @Test
    void replacementUsesIdentityEvenWithIdenticalValuesOrRevision() {
        var first = cache.read(snapshot(true));
        var equal = cache.read(snapshot(true));
        assertNotSame(first, equal);
        var changed = cache.read(snapshot(false));
        assertFalse(changed.features().enabled(OptionFeature.PROFILING));
        assertTrue(first.features().enabled(OptionFeature.PROFILING));
    }

    @Test
    void losingSupportClearsEvenIfTheSameSnapshotReturns() {
        assertNull(cache.read(null));
        var snapshot = snapshot(true);
        var first = cache.read(snapshot);
        assertNull(cache.read(null));
        assertNotSame(first, cache.read(snapshot));
    }

    @Test
    void reconnectDoesNotReuseThePreviousServersRevision() {
        assertFalse(cache.read(snapshot(false)).features().enabled(OptionFeature.PROFILING));
        cache.clear();
        assertNull(cache.read(null));
        assertTrue(cache.read(snapshot(true)).features().enabled(OptionFeature.PROFILING));
    }
}
