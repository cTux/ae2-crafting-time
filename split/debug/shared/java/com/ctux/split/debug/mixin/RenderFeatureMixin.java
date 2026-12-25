package com.ctux.split.debug.mixin;

import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.split.debug.DebugRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe Time's effective answer, including server restrictions. Time remains optional. */
@Pseudo
@Mixin(targets = "com.ctux.split.time.internal.mc1201.ClientOptionsRuntime", remap = false)
abstract class RenderFeatureMixin {
    @Inject(method = "enabled", at = @At("RETURN"), require = 0)
    private static void ae2craftingdebug$enabled(OptionFeature feature, CallbackInfoReturnable<Boolean> ci) {
        var trail = DebugRuntime.clientTrail();
        if (trail != null && ci.getReturnValueZ()) trail.feature(feature);
    }
}
