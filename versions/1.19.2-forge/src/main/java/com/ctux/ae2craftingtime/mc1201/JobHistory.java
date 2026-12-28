package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingJobStatus;
import appeng.api.stacks.GenericStack;
import com.ctux.ae2craftingtime.core.CraftProfiler;
import com.ctux.ae2craftingtime.core.ProfileAmounts;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.mc1201.legacy.core.mixin.GridStorageAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.fml.common.Mod;

public final class JobHistory extends SavedData {
    @Mod("ae2craftingcore")
    public static final class Bootstrap {
        public Bootstrap() {
            appeng.api.networking.GridServices.register(com.ctux.split.core.internal.GridIssues.class,
                    com.ctux.split.core.internal.GridIssues.class);
        }
    }

    private final CraftProfiler profiler = new CraftProfiler(32);

    private static JobHistory history(IGrid grid) {
        return grid.getPivot().getLevel().getServer().overworld().getDataStorage()
                .computeIfAbsent(JobHistory::load, JobHistory::new, "ae2craftingcore_jobs");
    }

    private static ProfileKey key(IGrid grid, GenericStack output) {
        var storage = ((GridStorageAccess) grid).craftingTimeStorage();
        return new ProfileKey("ae2:" + storage.getID(), output.what().getId().toString());
    }

    private static long amount(GenericStack output) {
        return ProfileAmounts.normalize(output.what().getId().toString(),
                output.what().getAmountPerUnit(), output.amount());
    }

    public static void record(IGrid grid, CraftingJobStatus job) {
        if (grid == null || job == null) return;
        var data = history(grid);
        var output = job.crafting();
        var key = key(grid, output);
        data.profiler.recordJob(key, ProfileAmounts.unit(key.outputId(), output.what().getAmountPerUnit()),
                amount(output), job.elapsedTimeNanos());
        data.setDirty();
    }

    public static double rate(IGrid grid, GenericStack output) {
        return history(grid).profiler.stats(key(grid, output))
                .map(stats -> stats.amountPerSecond() / amount(output)).orElse(0d);
    }

    public static long estimate(IGrid grid, GenericStack output, long elapsed) {
        return history(grid).profiler.remainingSeconds(key(grid, output), amount(output), elapsed);
    }

    private static JobHistory load(CompoundTag tag) {
        var data = new JobHistory();
        data.profiler.loadSamples(PersistedSamplesTag.readOutputs(tag.getList("outputs", Tag.TAG_COMPOUND)));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.put("outputs", PersistedSamplesTag.writeOutputs(profiler.snapshotSamples()));
        return tag;
    }
}
