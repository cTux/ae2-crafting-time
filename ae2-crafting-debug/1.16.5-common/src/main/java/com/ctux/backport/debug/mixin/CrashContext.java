package com.ctux.backport.debug.mixin;

import com.ctux.split.debug.SessionLog;
import net.minecraft.CrashReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrashReport.class)
abstract class CrashContext {
    @Inject(
            method = "<init>(Ljava/lang/String;Ljava/lang/Throwable;)V",
            at = @At("RETURN"),
            remap = false,
            require = 0)
    private void ctuxDescribe(String title, Throwable error, CallbackInfo ci) {
        try {
            SessionLog.describe((CrashReport) (Object) this);
        } catch (RuntimeException | LinkageError ignored) {
            // Diagnostics must never replace the original error.
        }
    }
}
