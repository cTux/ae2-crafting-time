package com.ctux.split.core.internal;

import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.ProfileKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public final class Incidents {
    private final Map<String, IssueHistory> networks = new HashMap<>();
    private final Map<Object, JobProgress> samples = new IdentityHashMap<>();

    public IssueHistory history(String network) {
        return networks.computeIfAbsent(network, ignored -> new IssueHistory());
    }

    public boolean tick(Object cpu, ProfileKey key, long remaining, long tick) {
        var previous = samples.get(cpu);
        var current = JobProgress.sample(previous, remaining, tick);
        if (current == previous) return false;
        samples.put(cpu, current);
        if (current.delayed()) {
            history(key.networkId())
                    .poll(
                            cpu,
                            tick,
                            List.of(new IssueHistory.Fault(key.outputId(), "DELAYED")),
                            ignored -> new IssueHistory.Detail(key.outputId(), "", List.of()));
            return true;
        }
        if (previous == null || !previous.delayed()) return false;
        history(key.networkId()).finish(cpu);
        return true;
    }

    public void finish(Object cpu, String network) {
        if (samples.remove(cpu) != null) history(network).finish(cpu);
    }

    public CompoundTag save() {
        CompoundTag result = new CompoundTag();
        networks.forEach(
                (network, history) -> {
                    var rows = new ListTag();
                    for (var row : history.snapshot()) {
                        var t = new CompoundTag();
                        t.putUUID("id", row.id());
                        t.putLong("tick", row.tick());
                        t.putString("output", row.fault().output());
                        rows.add(t);
                    }
                    result.put(network, rows);
                });
        return result;
    }

    public void load(CompoundTag saved) {
        networks.clear();
        samples.clear();
        for (String key : saved.getAllKeys()) {
            var rows = saved.getList(key, 10);
            var entries = new ArrayList<IssueHistory.Entry>();
            for (int i = 0; i < Math.min(rows.size(), IssueHistory.LIMIT); i++) {
                var row = rows.getCompound(i);
                String output = row.getString("output");
                if (!row.hasUUID("id")
                        || net.minecraft.resources.ResourceLocation.tryParse(output) == null)
                    continue;
                entries.add(
                        new IssueHistory.Entry(
                                row.getUUID("id"),
                                row.getLong("tick"),
                                new IssueHistory.Fault(output, "DELAYED"),
                                new IssueHistory.Detail(output, "", List.of()),
                                false));
            }
            history(key).restore(entries);
        }
    }
}
