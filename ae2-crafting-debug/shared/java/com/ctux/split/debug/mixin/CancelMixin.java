package com.ctux.split.debug.mixin;

import appeng.menu.AEBaseMenu;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.ctux.split.debug.CraftingTrail.Action;
import com.ctux.split.debug.DebugRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingCPUMenu.class, remap = false)
abstract class CancelMixin {
    @Inject(method = "cancelCrafting()V", at = @At("HEAD"), require = 0)
    private void ae2craftingdebug$cancel(CallbackInfo ci) {
        var trail = DebugRuntime.clientTrail();
        if (((AEBaseMenu) (Object) this).isClientSide() && trail != null)
            trail.request(Action.CANCEL_REQUESTED);
    }
}
