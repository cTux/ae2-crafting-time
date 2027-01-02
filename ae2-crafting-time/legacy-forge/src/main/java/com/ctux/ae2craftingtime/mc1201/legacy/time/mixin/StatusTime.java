package com.ctux.ae2craftingtime.mc1201.legacy.time.mixin;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.ctux.ae2craftingtime.mc1201.JobHistory;
import com.ctux.ae2craftingtime.mc1201.legacy.time.TimedMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CraftingCPUMenu.class, remap = false)
abstract class StatusTime implements TimedMenu {
    @Shadow private CraftingCPUCluster cpu;

    @Unique
    @GuiSync(1192)
    public long seconds;

    @Override
    public void updateCraftingTime() {
        var job = cpu == null ? null : cpu.getJobStatus();
        var grid = cpu == null ? null : cpu.getGrid();
        seconds =
                job == null || grid == null
                        ? 0
                        : JobHistory.estimate(grid, job.crafting(), job.elapsedTimeNanos());
    }

    @Override
    public long craftingSeconds() {
        return seconds;
    }
}
