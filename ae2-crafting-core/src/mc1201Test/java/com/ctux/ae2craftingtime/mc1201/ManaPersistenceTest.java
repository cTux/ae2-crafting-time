package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.CraftProfiler;
import com.ctux.ae2craftingtime.core.PersistedCraftSample;
import com.ctux.ae2craftingtime.core.PersistedOutputSamples;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ManaPersistenceTest {
    @Test
    void versionOneKeepsLegacyNetworkAndDropsOnlyMalformedSamples() {
        var sample = new CompoundTag();
        sample.putLong("amount", 8);
        sample.putLong("durationTicks", 27);
        var samples = new ListTag();
        samples.add(new CompoundTag());
        samples.add(sample);
        var output = new CompoundTag();
        output.putString("key", "minecraft:stone");
        output.putString("unit", "ITEM");
        output.put("samples", samples);
        var outputs = new ListTag();
        outputs.add(output);
        var expected = List.of(new PersistedOutputSamples(new ProfileKey("minecraft:stone"), ProfileUnit.ITEM,
                List.of(new PersistedCraftSample(8, 27))));
        assertEquals(1, PersistedSamplesTag.VERSION);
        assertEquals(expected, PersistedSamplesTag.readOutputs(outputs));
        samples.remove(0);
        output.putString("networkId", "");
        assertEquals(outputs, PersistedSamplesTag.writeOutputs(expected));
    }

    @Test
    void maximumRawSampleRoundTripsExactly() {
        var raw = List.of(new PersistedOutputSamples(new ProfileKey("grid", "minecraft:stone"), ProfileUnit.ITEM,
                List.of(new PersistedCraftSample(Long.MAX_VALUE, Long.MAX_VALUE))));
        assertEquals(raw, PersistedSamplesTag.readOutputs(PersistedSamplesTag.writeOutputs(raw)));
    }

    @Test
    void rawManaRoundTripsAndLegacyNbtMigratesOnlyOnce() {
        var key = new ProfileKey("grid", "botania:mana");
        var raw = List.of(new PersistedOutputSamples(key, ProfileUnit.MANA,
                List.of(new PersistedCraftSample(1, 20))));
        assertEquals(raw, PersistedSamplesTag.readOutputs(PersistedSamplesTag.writeOutputs(raw)));
        var legacy = List.of(new PersistedOutputSamples(key, ProfileUnit.MILLIBUCKET,
                List.of(new PersistedCraftSample(1, 20))));
        var profiler = new CraftProfiler(10);
        profiler.loadSamples(PersistedSamplesTag.readOutputs(PersistedSamplesTag.writeOutputs(legacy)));
        var converted = List.of(new PersistedOutputSamples(key, ProfileUnit.MANA,
                List.of(new PersistedCraftSample(1000, 20))));
        assertEquals(converted, profiler.snapshotSamples());
        profiler.loadSamples(PersistedSamplesTag.readOutputs(PersistedSamplesTag.writeOutputs(converted)));
        assertEquals(converted, profiler.snapshotSamples());
    }
}
