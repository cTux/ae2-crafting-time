package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEKey;
import cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimRequest;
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
@Mixin(targets = "cn.dancingsnow.neoecoae.grid.crafting.execution.output.ECOCraftingOutputDelivery", remap = false)
public abstract class NeoEcoDeliveryMixin {
    @Shadow @Final private ECOCraftingCPULogic host;
    @Unique private static final String AE2CT_COMPLETED =
            "Lcn/dancingsnow/neoecoae/grid/crafting/execution/cpu/ECOCraftingCPULogic;"
                    + "recordCompletedCraftingWork(JLappeng/api/stacks/AEKeyType;)V";

    // Observe the amount actually credited, before the last output can finish the job.
    // Simulations and delegating overloads never reach these three calls.
    @ModifyArgs(method = "insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;"
            + "Ljava/lang/Long;Ljava/lang/Boolean;)J", at = @At(value = "INVOKE", target = AE2CT_COMPLETED))
    private void ae2craftingtime$insert(Args args, AEKey key, long requested, Actionable mode,
            Long limit, Boolean flag) {
        ((NeoEcoGridObserver) host).ae2craftingtime$accepted(key, args.get(0));
    }

    @ModifyArgs(method = "insertExactForJob", at = @At(value = "INVOKE", target = AE2CT_COMPLETED))
    private void ae2craftingtime$exact(Args args, UUID id, AEKey key, BigInteger requested, Actionable mode) {
        ((NeoEcoGridObserver) host).ae2craftingtime$accepted(key, args.get(0));
    }

    @ModifyArgs(method = "claimCraftingOutput", at = @At(value = "INVOKE", target = AE2CT_COMPLETED))
    private void ae2craftingtime$claim(Args args, ECOCraftingOutputClaimRequest request) {
        ((NeoEcoGridObserver) host).ae2craftingtime$accepted(request.actualKey(), args.get(0));
    }
}
