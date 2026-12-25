package com.ctux.split.debug.mixin;

import appeng.menu.AEBaseMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.ctux.split.debug.CraftingTrail.Action;
import com.ctux.split.debug.DebugRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {CraftConfirmMenu.class, CraftingCPUMenu.class}, remap = false)
abstract class CraftActionMixin {
    @Inject(method = "startJob()V", at = @At("HEAD"), require = 0)
    private void ae2craftingdebug$submit(CallbackInfo ci) {
        var trail = DebugRuntime.clientTrail();
        if (((AEBaseMenu) (Object) this).isClientSide() && trail != null)
            trail.request(Action.SUBMIT_REQUESTED);
    }

    @Inject(method = "goBack()V", at = @At("HEAD"), require = 0)
    private void ae2craftingdebug$back(CallbackInfo ci) {
        var trail = DebugRuntime.clientTrail();
        if (((AEBaseMenu) (Object) this).isClientSide() && trail != null)
            trail.request(Action.PLAN_BACK);
    }

    @Inject(method = "cancelCrafting()V", at = @At("HEAD"), require = 0)
    private void ae2craftingdebug$cancel(CallbackInfo ci) {
        var trail = DebugRuntime.clientTrail();
        if (((AEBaseMenu) (Object) this).isClientSide() && trail != null)
            trail.request(Action.CANCEL_REQUESTED);
    }
}
