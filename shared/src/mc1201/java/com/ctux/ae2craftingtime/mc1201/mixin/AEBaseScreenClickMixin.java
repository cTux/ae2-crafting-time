package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.client.gui.AEBaseScreen;
import com.ctux.ae2craftingtime.mc1201.StatsClickHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AEBaseScreen.class)
public abstract class AEBaseScreenClickMixin {
    // Expanded AE adds its own overrides to both screens and delegates here.
    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2craftingtime$onScreenClick(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof StatsClickHandler handler && handler.ae2craftingtime$handleScreenClick(x, y, button)) {
            cir.setReturnValue(true);
        }
    }
}
