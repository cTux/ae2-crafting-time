package com.ctux.backport.core;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.core.Api;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.ctux.ae2craftingtime.core.CraftingJobEstimate;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Optional;
import java.util.Set;

public final class JobPrediction {
    public static CraftingJobEstimate start(
            CraftingCPUCluster cpu,
            IGrid grid,
            IAEItemStack output,
            Set<ICraftingPatternDetails> tasks) {
        var rows =
                Api.instance().storage().getStorageChannel(IItemStorageChannel.class).createList();
        cpu.getListOfItem(rows, CraftingItemList.ACTIVE);
        cpu.getListOfItem(rows, CraftingItemList.PENDING);
        var amounts = new HashMap<ProfileKey, Long>();
        for (var stack : rows)
            if (stack.getStackSize() > 0)
                amounts.merge(NetworkHistory.key(grid, stack), stack.getStackSize(), Long::sum);
        var patterns = new ArrayList<CraftingJobEstimate.Pattern>();
        for (var pattern : tasks) {
            var inputs = new ArrayList<Set<ProfileKey>>();
            var outputs = new ArrayList<ProfileKey>();
            for (var in : pattern.getInputs())
                if (in != null) inputs.add(Set.of(NetworkHistory.key(grid, in)));
            for (var out : pattern.getOutputs())
                if (out != null) outputs.add(NetworkHistory.key(grid, out));
            patterns.add(new CraftingJobEstimate.Pattern(1, outputs, inputs));
        }
        var key = NetworkHistory.key(grid, output);
        var graph =
                new CraftingJobEstimate(
                        key, amounts, CraftingJobEstimate.dependencies(amounts.keySet(), patterns));
        if (Settings.enabled(OptionFeature.ACCURACY_RECORDING)) {
            var history = NetworkHistory.of(grid);
            int known = 0;
            for (var row : amounts.keySet()) if (history.recipes.stats(row).isPresent()) known++;
            var estimate = remaining(graph, history);
            if (estimate.isPresent())
                history.accuracy.start(
                        key,
                        cpu,
                        estimate.get().durationMs() / 1000.0,
                        known,
                        amounts.size(),
                        grid.getPivot().getWorld().getLevelData().getGameTime(),
                        System.nanoTime());
        }
        return graph;
    }

    public static Optional<TtcEstimate> remaining(
            CraftingJobEstimate graph, NetworkHistory history) {
        if (graph == null) return Optional.empty();
        return graph.remainingEstimate(
                (key, amount) ->
                        history.recipes
                                .stats(key)
                                .flatMap(stats -> TimeEstimate.milliseconds(amount, stats)));
    }

    private JobPrediction() {}
}
