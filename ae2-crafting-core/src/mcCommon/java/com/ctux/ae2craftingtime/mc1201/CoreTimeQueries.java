package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import com.ctux.ae2craftingtime.core.CraftingBlockReason;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.RowStatsCollection;
import com.ctux.ae2craftingtime.core.StatsEntry;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Internal, menu-bound Time reads. The caller never receives a mutable engine store. */
public final class CoreTimeQueries {
    public record Rows(List<StatsEntry> entries, Map<String, Long> amounts, Map<String, Long> waiting,
            Map<String, CraftingBlockReason> reasons, Map<String, Integer> chance,
            Optional<TtcEstimate> remaining, boolean selectedCpuListed) {
        public Rows {
            entries = List.copyOf(entries);
            amounts = Map.copyOf(amounts);
            waiting = Map.copyOf(waiting);
            reasons = Map.copyOf(reasons);
            chance = Map.copyOf(chance);
        }

        static Rows unlistedCpu() {
            return new Rows(List.of(), Map.of(), Map.of(), Map.of(), Map.of(), Optional.empty(), false);
        }
    }

    public static Optional<Rows> rows(ServerPlayer viewer, IGrid grid, Object selectedCpu,
            List<String> keys, boolean includeInventory) {
        var context = CoreMenuAccess.current(viewer);
        if (context == null || context.grid() != grid || keys == null ||
                keys.size() > com.ctux.ae2craftingtime.core.PacketLimits.MAX_KEYS)
            return Optional.empty();
        try { keys = com.ctux.ae2craftingtime.core.PacketLimits.checkedKeys(keys); }
        catch (IllegalArgumentException invalid) { return Optional.empty(); }
        if (context.cpu() != selectedCpu && (context.cpu() != null || selectedCpu == null))
            return Optional.empty();
        if (selectedCpu != null && !(viewer.containerMenu instanceof appeng.menu.me.crafting.CraftingCPUMenu))
            return Optional.empty();
        if (context.cpu() == null && selectedCpu instanceof ICraftingCPU) {
            if (!(viewer.containerMenu instanceof CoreMenuAccess.Replacements replacements
                    && replacements.ae2craftingtime$replacement(grid) == selectedCpu)
                    && CoreMenuAccess.trinityCpu((appeng.menu.me.crafting.CraftingCPUMenu) viewer.containerMenu)
                    != selectedCpu) return Optional.empty();
        } else if (context.cpu() == null && selectedCpu != null) {
            // The optional AdvancedAE CPU is not an ICraftingCPU. Verify the native
            // menu's selected object instead of trusting Time's caller argument.
            if (!ServerOptionsRuntime.enabled(com.ctux.ae2craftingtime.core.OptionFeature.ADVANCED_AE))
                return Optional.empty();
            try {
                var actual = com.ctux.ae2craftingtime.core.IntegrationRead.field(
                        viewer.containerMenu, appeng.menu.me.crafting.CraftingCPUMenu.class,
                        "advancedAE$advCpu", Object.class);
                if (actual != selectedCpu) return Optional.empty();
            } catch (com.ctux.ae2craftingtime.core.IntegrationRead.Failure failure) {
                return Optional.empty();
            }
        }
        if (selectedCpu instanceof ICraftingCPU cpu && !grid.getCraftingService().getCpus().contains(cpu)) {
            // The still-open native menu remains authoritative, but an unpowered CPU can
            // leave the service list. Send only an empty row response to clear old badges.
            return Optional.of(Rows.unlistedCpu());
        }
        var scope = CoreMenuAccess.profileScope(viewer.containerMenu, selectedCpu);
        var entries = new ArrayList<StatsEntry>();
        var waiting = new HashMap<String, Long>();
        var reasons = new HashMap<String, CraftingBlockReason>();
        var chance = new HashMap<String, Integer>();
        long tick = viewer.level().getGameTime();
        var networkId = ProfilerBridge.networkId(grid);
        var missing = ProfilerBridge.blockReasons(scope, grid, tick);
        for (var key : keys) {
            var profile = new ProfileKey(networkId, key);
            if (missing.containsKey(profile)) reasons.put(key, missing.get(profile));
            ProfilerBridge.chanceOutput(scope, profile).ifPresent(value -> chance.put(key, value));
            ProfilerBridge.entry(profile, new ProfileKey(key), scope, tick).ifPresent(entries::add);
            ProfilerBridge.waitingTicks(profile, scope, tick).ifPresent(value -> waiting.put(key, value));
        }
        var amounts = RowStatsCollection.amounts(includeInventory, keys,
                () -> grid.getStorageService().getInventory().getAvailableStacks(),
                entry -> entry.getKey().getId().toString(), entry -> entry.getLongValue());
        return Optional.of(new Rows(entries, amounts, waiting, reasons, chance,
                ProfilerBridge.remainingJobEstimate(scope, grid, tick), true));
    }

    /** Whole-list estimates are still bounded by the caller's decoded request. */
    public static Optional<TtcEstimate> remainingInCurrentGrid(ServerPlayer viewer, IGrid grid,
            ICraftingCPU cpu) {
        var context = CoreMenuAccess.current(viewer);
        if (context == null || context.grid() != grid || cpu == null ||
                !grid.getCraftingService().getCpus().contains(cpu)) return Optional.empty();
        return ProfilerBridge.remainingJobEstimate(CoreMenuAccess.profileScope(viewer.containerMenu, cpu),
                grid, viewer.level().getGameTime());
    }

    private CoreTimeQueries() { }
}
