package com.ctux.split.debug.mixin;

import appeng.menu.me.crafting.CraftAmountMenu;
import com.ctux.split.debug.DebugRuntime;
import com.ctux.split.debug.client.CraftingScreens;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftAmountMenu.class, remap = false)
abstract class AmountMixin {
    @Inject(method = "confirm(IZ)V", at = @At("HEAD"), require = 0)
    private void ae2craftingdebug$legacy(int amount, boolean flag, CallbackInfo ci) {
        ae2craftingdebug$amount(amount);
    }

    @Inject(method = "confirm(IZZ)V", at = @At("HEAD"), require = 0)
    private void ae2craftingdebug$confirm(int amount, boolean stock, boolean auto, CallbackInfo ci) {
        ae2craftingdebug$amount(amount);
    }

    @Unique
    private void ae2craftingdebug$amount(int amount) {
        var menu = (CraftAmountMenu) (Object) this;
        var trail = DebugRuntime.clientTrail();
        if (menu.isClientSide() && trail != null) {
            trail.confirm(CraftingScreens.item(menu), amount);
        }
    }
}
