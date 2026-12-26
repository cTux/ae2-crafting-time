package com.ctux.ae2craftingtime.mc1201.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Let Thunderbolt populate the fork's existing job before Crafting Tree serializes the summary. */
@Pseudo
@Mixin(targets = "com.moakiee.thunderbolt.ae2.crafting.Ae2CraftingTreeSummaryBridge", remap = false)
public abstract class ThunderboltTreeSummaryMixin {
    @ModifyArg(method = "attachSupportedIntegration", index = 0, require = 2,
            at = @At(value = "INVOKE", target = "Ljava/lang/Class;forName("
                    + "Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;"))
    private static String ae2craftingtime$treeApi(String name) {
        return name.replace("com.neuvillette.ae2ct.api.", "com.vcwdfca.ae2ct.api.");
    }
}
