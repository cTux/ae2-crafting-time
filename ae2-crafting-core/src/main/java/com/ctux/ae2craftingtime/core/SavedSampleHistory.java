package com.ctux.ae2craftingtime.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Indexed immutable histories; serializers receive a stable list, never the mutable map. */
public final class SavedSampleHistory {
    private final Map<ProfileKey, PersistedOutputSamples> outputs = new LinkedHashMap<>();

    /** Skip invalid headers before reading a potentially large sample list. */
    public static Optional<PersistedOutputSamples> decode(String networkId, String outputId, String unitName,
            Supplier<List<PersistedCraftSample>> readSamples) {
        ProfileUnit unit;
        try {
            PacketLimits.checkedOutputId(outputId);
            unit = ProfileUnit.valueOf(unitName);
        } catch (IllegalArgumentException invalidHeader) {
            return Optional.empty();
        }
        var samples = readSamples.get();
        return samples.isEmpty() ? Optional.empty()
                : Optional.of(new PersistedOutputSamples(new ProfileKey(networkId, outputId), unit, samples));
    }

    public synchronized void replace(List<PersistedOutputSamples> samples) {
        outputs.clear();
        update(samples);
    }

    public synchronized void update(List<PersistedOutputSamples> changes) {
        for (var output : changes) {
            if (output.samples().isEmpty()) outputs.remove(output.key());
            else outputs.put(output.key(), output);
        }
    }

    public synchronized List<PersistedOutputSamples> snapshot() {
        return List.copyOf(outputs.values());
    }
}
