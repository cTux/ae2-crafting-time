package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftConfirmTableRenderer;
import appeng.container.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.backport.time.TimeDisplay;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftConfirmTableRenderer.class, remap = false)
public abstract class CraftConfirmRows {
    @Inject(
            method =
                    "getEntryTooltip(Lappeng/container/me/crafting/CraftingPlanSummaryEntry;)Ljava/util/List;",
            at = @At("RETURN"),
            require = 0)
    private void ctuxHover(
            CraftingPlanSummaryEntry entry, CallbackInfoReturnable<List<Component>> result) {
        TimeDisplay.row(result.getReturnValue(), entry.getItem(), entry.getCraftAmount());
        TimeDisplay.variant(result.getReturnValue(), entry, true);
        TimeDisplay.hover(entry.getItem(), entry.getCraftAmount(), result.getReturnValue());
    }

    @Inject(
            method =
                    "getEntryDescription(Lappeng/container/me/crafting/CraftingPlanSummaryEntry;)Ljava/util/List;",
            at = @At("RETURN"),
            require = 0)
    private void ctuxRow(
            CraftingPlanSummaryEntry entry, CallbackInfoReturnable<List<Component>> result) {
        TimeDisplay.variant(result.getReturnValue(), entry, false);
        if (entry.getMissingAmount() == 0)
            TimeDisplay.compact(
                    result.getReturnValue(),
                    entry.getStoredAmount(),
                    entry.getCraftAmount(),
                    0,
                    true);
        TimeDisplay.row(result.getReturnValue(), entry.getItem(), entry.getCraftAmount());
    }
}
