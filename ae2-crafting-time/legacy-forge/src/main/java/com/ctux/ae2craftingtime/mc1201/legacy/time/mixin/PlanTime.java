package com.ctux.ae2craftingtime.mc1201.legacy.time.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.crafting.CraftConfirmMenu;
import com.ctux.ae2craftingtime.mc1201.JobHistory;
import com.ctux.ae2craftingtime.mc1201.legacy.time.TimedMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CraftConfirmMenu.class, remap = false)
abstract class PlanTime implements TimedMenu {
    @Shadow private ICraftingPlan result;

    @Shadow
    protected abstract IGrid getGrid();

    @Unique
    @GuiSync(1192)
    public long seconds;

    @Override
    public void updateCraftingTime() {
        var grid = getGrid();
        seconds =
                result == null || grid == null
                        ? 0
                        : JobHistory.estimate(grid, result.finalOutput(), 0);
    }

    @Override
    public long craftingSeconds() {
        return seconds;
    }
}
