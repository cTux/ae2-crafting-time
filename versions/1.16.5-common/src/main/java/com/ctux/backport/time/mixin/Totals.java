package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.me.crafting.CraftingCPUScreen;
import com.ctux.backport.time.TimeDisplay;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
        value = {CraftConfirmScreen.class, CraftingCPUScreen.class},
        remap = false)
public abstract class Totals {
    @Inject(method = "drawFG", at = @At("HEAD"), require = 0)
    private void ctuxBegin(CallbackInfo ci) {
        TimeDisplay.beginRows();
    }

    @Inject(method = "drawFG", at = @At("RETURN"), require = 0)
    private void ctuxTotal(PoseStack pose, int x, int y, int mx, int my, CallbackInfo ci) {
        TimeDisplay.total(pose);
    }
}
