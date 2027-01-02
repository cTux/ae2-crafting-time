package com.ctux.backport.time.mixin;

import appeng.client.gui.AEBaseScreen;
import com.ctux.backport.time.TimeDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AEBaseScreen.class, remap = false)
public abstract class RowClicks {
    @Inject(
            method = {"func_231044_a_(DDI)Z", "method_25402(DDI)Z", "mouseClicked(DDI)Z"},
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void ctuxClick(double x, double y, int button, CallbackInfoReturnable<Boolean> result) {
        if (TimeDisplay.click(x, y, button)) result.setReturnValue(true);
    }
}
