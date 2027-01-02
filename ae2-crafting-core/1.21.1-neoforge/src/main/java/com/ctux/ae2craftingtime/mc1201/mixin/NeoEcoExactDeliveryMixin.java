package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEKey;
import cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic;
import com.ctux.ae2craftingtime.mc1201.NeoEcoGridObserver;
import java.math.BigInteger;
import java.util.UUID;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Pseudo
@Mixin(
        targets =
                "cn.dancingsnow.neoecoae.grid.crafting.execution.output.ECOCraftingOutputDelivery",
        remap = false)
public abstract class NeoEcoExactDeliveryMixin {
    @Shadow @Final private ECOCraftingCPULogic host;

    @Unique
    private static final String AE2CT_COMPLETED =
            "Lcn/dancingsnow/neoecoae/grid/crafting/execution/cpu/ECOCraftingCPULogic;"
                    + "recordCompletedCraftingWork(JLappeng/api/stacks/AEKeyType;)V";

    @ModifyArgs(method = "insertExactForJob", at = @At(value = "INVOKE", target = AE2CT_COMPLETED))
    private void ae2craftingtime$exact(
            Args args, UUID id, AEKey key, BigInteger requested, Actionable mode) {
        ((NeoEcoGridObserver) host).ae2craftingtime$accepted(key, args.get(0));
    }
}
