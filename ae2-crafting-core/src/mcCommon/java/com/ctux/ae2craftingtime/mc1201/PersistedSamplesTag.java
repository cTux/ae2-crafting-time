package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.PersistedCraftSample;
import com.ctux.ae2craftingtime.core.PersistedOutputSamples;
import com.ctux.ae2craftingtime.core.SavedSampleHistory;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

final class PersistedSamplesTag {
    static final int VERSION = 1;

    static List<PersistedOutputSamples> readOutputs(ListTag outputs) {
        var persisted = new ArrayList<PersistedOutputSamples>();
        for (var outputTag : outputs) {
            if (!(outputTag instanceof CompoundTag output)) {
                continue;
            }
            SavedSampleHistory.decode(SampleTagAccess.text(output, "networkId"),
                    SampleTagAccess.text(output, "key"), SampleTagAccess.text(output, "unit"),
                    () -> readSamples(SampleTagAccess.samples(output))).ifPresent(persisted::add);
        }
        return persisted;
    }

    private static List<PersistedCraftSample> readSamples(ListTag tags) {
        var samples = new ArrayList<PersistedCraftSample>();
        for (var tag : tags) {
            if (tag instanceof CompoundTag sample) {
                long amount = SampleTagAccess.number(sample, "amount");
                long duration = SampleTagAccess.number(sample, "durationTicks");
                if (PersistedCraftSample.valid(amount, duration)) {
                    samples.add(new PersistedCraftSample(amount, duration));
                }
            }
        }
        return samples;
    }

    static ListTag writeOutputs(List<PersistedOutputSamples> outputs) {
        var outputTags = new ListTag();
        for (var output : outputs) {
            var tag = new CompoundTag();
            tag.putString("networkId", output.key().networkId());
            tag.putString("key", output.key().outputId());
            tag.putString("unit", output.unit().name());
            var sampleTags = new ListTag();
            for (var sample : output.samples()) {
                var sampleTag = new CompoundTag();
                sampleTag.putLong("amount", sample.amount());
                sampleTag.putLong("durationTicks", sample.durationTicks());
                sampleTags.add(sampleTag);
            }
            tag.put("samples", sampleTags);
            outputTags.add(tag);
        }
        return outputTags;
    }

    private PersistedSamplesTag() {
    }
}
