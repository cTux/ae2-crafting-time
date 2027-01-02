package com.ctux.split.core.internal;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridService;
import appeng.api.networking.IGridServiceProvider;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.PacketLimits;
import com.ctux.ae2craftingtime.mc1201.JobHistory;
import com.ctux.ae2craftingtime.mc1201.LegacyOutput;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;

/** AE2 12 exposes whole-job progress. Sample it once per second, never per menu viewer. */
public final class GridIssues implements IGridService, IGridServiceProvider {
    private final IGrid grid;
    private final IssueHistory history = new IssueHistory();
    private boolean loaded;

    IssueHistory history() {
        if (!loaded) {
            restore(JobHistory.incidents(grid));
            loaded = true;
        }
        return history;
    }

    private final Map<ICraftingCPU, Watch> jobs = new IdentityHashMap<>();
    private int ticks;

    private record Watch(AEKey output, JobProgress progress) {}

    public GridIssues(IGrid grid) {
        this.grid = grid;
    }

    @Override
    public void onServerEndTick() {
        if (++ticks < 20 || grid.isEmpty()) return;
        ticks = 0;
        var cpus = grid.getCraftingService().getCpus();
        for (var cpu : List.copyOf(jobs.keySet())) {
            if (!cpus.contains(cpu) || !cpu.isBusy()) finish(cpu, false);
        }
        long now = grid.getPivot().getLevel().getGameTime();
        for (var cpu : cpus) {
            var status = cpu.getJobStatus();
            if (status == null) continue;
            var key = status.crafting().what();
            var last = jobs.get(cpu);
            if (last == null || !last.output.equals(key)) {
                finish(cpu, false);
                last = null;
                DebugHub.beginJob(cpu);
                report(cpu, key, DebugEvent.Kind.JOB_STARTED, DebugEvent.Outcome.STARTED);
            }
            var progress = last == null ? null : last.progress;
            var next = JobProgress.sample(progress, status.progress(), now);
            if (next == progress) continue;
            jobs.put(cpu, new Watch(key, next));
            if (!next.delayed()) {
                if (last != null && last.progress.delayed()) resolve(cpu, last.output);
            } else {
                var fault = new IssueHistory.Fault(LegacyOutput.id(key), "DELAYED");
                history().poll(cpu, now, List.of(fault), ignored -> providers(key));
                save();
                report(cpu, key, DebugEvent.Kind.INCIDENT_OPENED, DebugEvent.Outcome.STALLED);
            }
        }
    }

    private IssueHistory.Detail providers(AEKey key) {
        var positions = new LinkedHashSet<Long>();
        var level = grid.getPivot().getLevel();
        for (var node : grid.getNodes()) {
            if (node.getLevel() != level || !(node.getOwner() instanceof BlockEntity host))
                continue;
            var provider = node.getService(ICraftingProvider.class);
            if (provider != null
                    && provider.getAvailablePatterns().stream()
                            .anyMatch(pattern -> pattern.getPrimaryOutput().what().equals(key))) {
                positions.add(host.getBlockPos().asLong());
                if (positions.size() == PacketLimits.MAX_HIGHLIGHT_POSITIONS) break;
            }
        }
        return new IssueHistory.Detail(
                key.getDisplayName().getString(),
                level.dimension().location().toString(),
                List.copyOf(positions));
    }

    private void resolve(ICraftingCPU cpu, AEKey key) {
        history.finish(cpu);
        report(cpu, key, DebugEvent.Kind.INCIDENT_RESOLVED, DebugEvent.Outcome.RECOVERED);
    }

    public void finish(ICraftingCPU cpu, boolean completed) {
        var watch = jobs.remove(cpu);
        if (watch == null) return;
        if (watch.progress.delayed()) resolve(cpu, watch.output);
        report(
                cpu,
                watch.output,
                completed ? DebugEvent.Kind.JOB_FINISHED : DebugEvent.Kind.JOB_CANCELLED,
                completed ? DebugEvent.Outcome.COMPLETED : DebugEvent.Outcome.CANCELLED);
        DebugHub.endJob(cpu);
    }

    private static void report(
            ICraftingCPU cpu, AEKey key, DebugEvent.Kind kind, DebugEvent.Outcome outcome) {
        var token = DebugHub.job(cpu);
        if (token != null)
            DebugHub.emit(
                    DebugEvent.Side.SERVER,
                    () ->
                            DebugEvent.of(
                                    DebugEvent.Side.SERVER,
                                    DebugEvent.Module.CORE,
                                    kind,
                                    token,
                                    DebugEvent.safeResource(LegacyOutput.id(key)),
                                    outcome));
    }

    private void save() {
        var tag = new net.minecraft.nbt.ListTag();
        for (var row : history.snapshot()) {
            var t = new net.minecraft.nbt.CompoundTag();
            t.putUUID("id", row.id());
            t.putLong("tick", row.tick());
            t.putString("output", row.fault().output());
            t.putString("name", row.detail().name());
            t.putString("dimension", row.detail().dimension());
            t.putLongArray("providers", row.detail().positions());
            tag.add(t);
        }
        JobHistory.saveIncidents(grid, tag);
    }

    private void restore(net.minecraft.nbt.ListTag tag) {
        var saved = new ArrayList<IssueHistory.Entry>();
        for (int i = 0; i < Math.min(tag.size(), IssueHistory.LIMIT); i++) {
            var t = tag.getCompound(i);
            String output = t.getString("output");
            if (!t.hasUUID("id")
                    || net.minecraft.resources.ResourceLocation.tryParse(output) == null) continue;
            var positions =
                    Arrays.stream(t.getLongArray("providers"))
                            .limit(PacketLimits.MAX_HIGHLIGHT_POSITIONS)
                            .boxed()
                            .toList();
            saved.add(
                    new IssueHistory.Entry(
                            t.getUUID("id"),
                            t.getLong("tick"),
                            new IssueHistory.Fault(output, "DELAYED"),
                            new IssueHistory.Detail(
                                    t.getString("name"), t.getString("dimension"), positions),
                            false));
        }
        history.restore(saved);
    }
}
