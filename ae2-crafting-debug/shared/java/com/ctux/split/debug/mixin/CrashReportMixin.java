package com.ctux.split.debug.mixin;

import com.ctux.split.debug.DebugRuntime;
import net.minecraft.CrashReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrashReport.class)
abstract class CrashReportMixin {
    @Inject(method = "<init>(Ljava/lang/String;Ljava/lang/Throwable;)V", at = @At("RETURN"),
            remap = false, require = 0)
    private void ae2craftingdebug$describe(String title, Throwable cause, CallbackInfo ci) {
        try {
            DebugRuntime.describeCrash(((CrashReport) (Object) this).getSystemReport(), cause);
        } catch (RuntimeException | LinkageError ignored) {
            // Never replace the original crash with a diagnostics failure.
        }
    }
}
