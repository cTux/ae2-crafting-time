package com.ctux.split.core.internal;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.ISecurityGrid;
import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.backport.core.Settings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class Incidents {
    public static BiConsumer<ServerPlayer, String> notifyDelay = (player, resource) -> {};

    private static void event(Object cpu, boolean opened) {
        DebugHub.emit(
                DebugEvent.Side.SERVER,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.SERVER,
                                DebugEvent.Module.CORE,
                                opened
                                        ? DebugEvent.Kind.INCIDENT_OPENED
                                        : DebugEvent.Kind.INCIDENT_RESOLVED,
                                DebugHub.job(cpu),
                                null,
                                opened
                                        ? DebugEvent.Outcome.STALLED
                                        : DebugEvent.Outcome.RECOVERED));
    }

    private final Map<String, IssueHistory> networks = new HashMap<>();
    private final Map<Object, JobProgress> samples = new IdentityHashMap<>();

    public IssueHistory history(String network) {
        return networks.computeIfAbsent(network, ignored -> new IssueHistory());
    }

    private record JobProgress(long amount, long since, boolean delayed) {
        static JobProgress sample(JobProgress previous, long amount, long tick) {
            if (previous == null || previous.amount != amount)
                return new JobProgress(amount, tick, false);
            if (!previous.delayed
                    && tick - previous.since >= 20L * Settings.server().minimumNoProgressSeconds())
                return new JobProgress(amount, previous.since, true);
            return previous;
        }
    }

    public boolean tick(
            Object cpu,
            ProfileKey key,
            long remaining,
            long tick,
            IGrid grid,
            Collection<ICraftingPatternDetails> patterns,
            UUID requester) {
        var previous = samples.get(cpu);
        var current = JobProgress.sample(previous, remaining, tick);
        if (current == previous) return false;
        samples.put(cpu, current);
        if (current.delayed()) {
            event(cpu, true);
            if (requester != null
                    && Settings.enabled(OptionFeature.SHOW_CHAT_MESSAGES)
                    && Settings.enabled(OptionFeature.NOTIFY_ON_DELAYED)) {
                var level = (ServerLevel) grid.getPivot().getWorld();
                var player = level.getServer().getPlayerList().getPlayer(requester);
                ISecurityGrid security = grid.getCache(ISecurityGrid.class);
                if (player != null && security.hasPermission(player, SecurityPermissions.CRAFT))
                    notifyDelay.accept(player, key.outputId());
            }
            ProviderCheck.poll(history(key.networkId()), cpu, key, tick, grid, patterns);
            return true;
        }
        if (previous == null || !previous.delayed()) return false;
        event(cpu, false);
        history(key.networkId()).finish(cpu);
        return true;
    }

    public void finish(Object cpu, String network) {
        var sample = samples.remove(cpu);
        if (sample != null && sample.delayed()) {
            event(cpu, false);
            history(network).finish(cpu);
        }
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
                        t.putString("reason", row.fault().reason());
                        t.putString("dimension", row.detail().dimension());
                        t.putLongArray(
                                "positions",
                                row.detail().positions().stream()
                                        .mapToLong(Long::longValue)
                                        .toArray());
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
                if (!row.hasUUID("id") || ResourceLocation.tryParse(output) == null) continue;
                entries.add(
                        new IssueHistory.Entry(
                                row.getUUID("id"),
                                row.getLong("tick"),
                                new IssueHistory.Fault(
                                        output,
                                        row.contains("reason")
                                                ? row.getString("reason")
                                                : "DELAYED"),
                                new IssueHistory.Detail(
                                        output,
                                        row.getString("dimension"),
                                        Arrays.stream(row.getLongArray("positions"))
                                                .limit(16)
                                                .boxed()
                                                .toList()),
                                false));
            }
            history(key).restore(entries);
        }
    }
}
