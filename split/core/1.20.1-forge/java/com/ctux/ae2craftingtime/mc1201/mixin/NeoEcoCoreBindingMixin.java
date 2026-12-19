package com.ctux.ae2craftingtime.mc1201.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lets only NeoEco's verified 20.5 external caller find Core's existing bridge. */
@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.integration.ae2craftingtime.ECOCraftingTimeCompat$Binding", remap = false)
public abstract class NeoEcoCoreBindingMixin {
    @ModifyArg(method = "resolve", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/ModList;isLoaded(Ljava/lang/String;)Z"), index = 0, remap = false)
    private static String ae2craftingcore$bridgeOwner(String modId) {
        if (!"ae2craftingtime".equals(modId)) throw new IllegalStateException("NeoEco bridge guard changed");
        return "ae2craftingcore";
    }
}
