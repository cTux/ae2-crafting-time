package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;

/** Returns the simulated machine's FE through AE2's native CPU output route. */
final class CoreForgeFluxOutput {
    static boolean insert(IGrid grid, AEKey key, long amount, IActionSource source) {
        if (!(grid.getCraftingService() instanceof CraftingService crafting))
            throw new IllegalStateException("Forge AppFlux fixture has no native AE2 crafting service");
        var waiting = crafting.getCpus().stream()
                .filter(cpu -> cpu instanceof CraftingCPUCluster cluster && cluster.getGrid() == grid &&
                        cpu.isBusy() && cpu.getJobStatus() != null && cpu.getJobStatus().crafting() != null &&
                        key.equals(cpu.getJobStatus().crafting().what()) &&
                        cluster.craftingLogic.getWaitingFor(key) >= amount)
                .toList();
        if (waiting.isEmpty()) return false;
        if (waiting.size() != 1)
            throw new IllegalStateException("Forge AppFlux output has multiple waiting native CPUs");

        // Standalone jobs have no requester. CraftingLink.insert therefore returns zero even
        // when CraftingCpuLogic consumes the final output and finishes the job.
        var consumedByRequester = crafting.insertIntoCpus(key, amount, Actionable.MODULATE);
        var cpu = waiting.get(0);
        if (consumedByRequester != 0 || cpu.isBusy())
            throw new IllegalStateException("Forge AppFlux CPU did not finish its standalone output: requester=" +
                    consumedByRequester + " busy=" + cpu.isBusy());
        var stored = grid.getStorageService().getInventory().insert(key, amount, Actionable.MODULATE, source);
        if (stored != amount)
            throw new IllegalStateException("Forge AppFlux output was not accepted by its AE2 storage cell: " + stored);
        return true;
    }

    private CoreForgeFluxOutput() { }
}
