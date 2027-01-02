package com.ctux.ae2craftingtime.api;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.data.IAEItemStack;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.Settings;
import java.util.IdentityHashMap;
import java.util.OptionalDouble;
import net.minecraft.server.level.ServerLevel;

/** Logical-server API for third-party CPUs. AE2 8 uses jobs and item stacks. */
public final class ExternalCpuProfiling {
    private ExternalCpuProfiling() {}

    private static final class Job {
        final NetworkHistory history;
        final ProfileKey key;
        final long amount;
        final long start = System.nanoTime();
        boolean interrupted;

        Job(IGrid grid, IAEItemStack output) {
            history = NetworkHistory.of(grid);
            key = NetworkHistory.key(grid, output);
            amount = output.getStackSize();
        }
    }

    private static final IdentityHashMap<ICraftingCPU, Job> jobs = new IdentityHashMap<>();

    public static void startJob(
            ICraftingCPU cpu, IGrid grid, ICraftingJob plan, IActionSource source, long tick) {
        if (!Settings.onServerThread()
                || cpu == null
                || grid == null
                || plan == null
                || plan.isSimulation()
                || plan.getOutput() == null
                || plan.getOutput().getStackSize() <= 0
                || !Settings.enabled(OptionFeature.PROFILING)) return;
        if (!(grid.getPivot().getWorld() instanceof ServerLevel)) return;
        finishJob(cpu, false, tick);
        var job = new Job(grid, plan.getOutput());
        jobs.put(cpu, job);
        if (source != null)
            source.player()
                    .ifPresent(owner -> job.history.recipes.setJobOwner(cpu, owner.getUUID()));
    }

    private static Job tracked(ICraftingCPU cpu, IGrid grid, IAEItemStack output, long amount) {
        if (!Settings.onServerThread() || grid == null || output == null || amount <= 0)
            return null;
        Job job = jobs.get(cpu);
        return job != null && job.key.networkId().equals(NetworkHistory.network(grid)) ? job : null;
    }

    public static void expectOutput(
            ICraftingCPU cpu, IGrid grid, IAEItemStack output, long amount, long tick) {
        Job job = tracked(cpu, grid, output, amount);
        if (job != null)
            job.history.recipes.start(
                    NetworkHistory.key(grid, output), cpu, amount, ProfileUnit.ITEM, tick);
    }

    public static void acceptOutput(
            ICraftingCPU cpu, IGrid grid, IAEItemStack output, long amount, long tick) {
        Job job = tracked(cpu, grid, output, amount);
        if (job != null
                && job.history.recipes.completeDispatched(
                        NetworkHistory.key(grid, output), cpu, amount, tick)) {
            job.history.recipes.flushCompletedSamples();
            job.history.setDirty();
        }
    }

    public static void finishJob(ICraftingCPU cpu, boolean success, long tick) {
        if (!Settings.onServerThread()) return;
        Job job = jobs.remove(cpu);
        if (job == null) return;
        job.history.recipes.clearPending(cpu);
        if (success && !job.interrupted) {
            job.history.profiler.recordJob(
                    job.key, ProfileUnit.ITEM, job.amount, System.nanoTime() - job.start);
            job.history.setDirty();
        }
    }

    public static void setSuspended(ICraftingCPU cpu, boolean suspended, long tick) {
        if (!Settings.onServerThread()) return;
        Job job = jobs.get(cpu);
        if (job == null) return;
        job.interrupted |= suspended;
        job.history.recipes.setSuspended(cpu, suspended, tick);
    }

    public static OptionalDouble remainingMillis(ICraftingCPU cpu) {
        if (!Settings.onServerThread()) return OptionalDouble.empty();
        Job job = jobs.get(cpu);
        if (job == null || !cpu.isBusy() || job.history.recipes.isSuspended(cpu))
            return OptionalDouble.empty();
        long seconds =
                job.history.profiler.remainingSeconds(
                        job.key, job.amount, System.nanoTime() - job.start);
        return seconds < 0 ? OptionalDouble.empty() : OptionalDouble.of(seconds * 1000.0);
    }

    public static void stop() {
        if (Settings.onServerThread()) jobs.clear();
    }
}
