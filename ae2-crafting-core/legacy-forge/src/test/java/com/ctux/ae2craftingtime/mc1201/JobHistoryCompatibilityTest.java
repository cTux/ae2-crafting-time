package com.ctux.ae2craftingtime.mc1201;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ctux.ae2craftingtime.core.CraftProfiler;
import com.ctux.ae2craftingtime.core.PersistedCraftSample;
import com.ctux.ae2craftingtime.core.PersistedOutputSamples;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class JobHistoryCompatibilityTest {
    @Test
    void wholeJobHistoryMigratesOldManaOnceAndSkipsBadSamples() {
        var samples = new ListTag();
        samples.add(sample(3, 40));
        samples.add(sample(-1, 20));
        samples.add(sample(2, 0));
        samples.add(sample(Long.MAX_VALUE, 20));
        var output = new CompoundTag();
        output.putString("networkId", "ae2:42");
        output.putString("key", "botania:mana");
        output.putString("unit", "MILLIBUCKET");
        output.put("samples", samples);
        var outputs = new ListTag();
        outputs.add(output);
        var unknown = output.copy();
        unknown.putString("unit", "UNKNOWN");
        outputs.add(unknown);
        var original = outputs.copy();

        var profiler = new CraftProfiler(32);
        profiler.loadSamples(PersistedSamplesTag.readOutputs(outputs));
        var expected =
                new PersistedOutputSamples(
                        new ProfileKey("ae2:42", "botania:mana"),
                        ProfileUnit.MANA,
                        List.of(new PersistedCraftSample(3000, 40)));
        assertEquals(List.of(expected), profiler.snapshotSamples());
        assertEquals(original, outputs);

        var saved = PersistedSamplesTag.writeOutputs(profiler.snapshotSamples());
        var restored = new CraftProfiler(32);
        restored.loadSamples(PersistedSamplesTag.readOutputs(saved));
        assertEquals(List.of(expected), restored.snapshotSamples());
    }

    private static CompoundTag sample(long amount, long ticks) {
        var tag = new CompoundTag();
        tag.putLong("amount", amount);
        tag.putLong("durationTicks", ticks);
        return tag;
    }
}
