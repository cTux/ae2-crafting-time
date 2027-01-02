package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftingStatusTableRenderer;
import appeng.container.me.crafting.CraftingStatusEntry;
import com.ctux.backport.time.TimeDisplay;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingStatusTableRenderer.class, remap = false)
public abstract class CraftingStatusRows {
    @Inject(
            method =
                    "getEntryTooltip(Lappeng/container/me/crafting/CraftingStatusEntry;)Ljava/util/List;",
            at = @At("RETURN"),
            require = 0)
    private void ctuxHover(
            CraftingStatusEntry entry, CallbackInfoReturnable<List<Component>> result) {
        TimeDisplay.row(
                result.getReturnValue(),
                entry.getItem(),
                entry.getActiveAmount() + entry.getPendingAmount());
        TimeDisplay.storage(result.getReturnValue(), entry, true);
        TimeDisplay.hover(
                entry.getItem(),
                entry.getActiveAmount() + entry.getPendingAmount(),
                result.getReturnValue());
    }

    @Inject(
            method =
                    "getEntryDescription(Lappeng/container/me/crafting/CraftingStatusEntry;)Ljava/util/List;",
            at = @At("RETURN"),
            require = 0)
    private void ctuxRow(
            CraftingStatusEntry entry, CallbackInfoReturnable<List<Component>> result) {
        TimeDisplay.compact(
                result.getReturnValue(),
                entry.getStoredAmount(),
                entry.getActiveAmount(),
                entry.getPendingAmount(),
                false);
        TimeDisplay.storage(result.getReturnValue(), entry, false);
        TimeDisplay.row(
                result.getReturnValue(),
                entry.getItem(),
                entry.getActiveAmount() + entry.getPendingAmount());
    }
}
