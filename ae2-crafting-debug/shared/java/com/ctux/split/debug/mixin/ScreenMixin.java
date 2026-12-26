package com.ctux.split.debug.mixin;

import com.ctux.split.debug.client.CraftingScreens;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ScreenMixin {
    @Inject(method = "setScreen", at = @At("RETURN"), require = 0)
    private void ae2craftingdebug$screen(CallbackInfo ci) {
        CraftingScreens.observe();
    }
}
