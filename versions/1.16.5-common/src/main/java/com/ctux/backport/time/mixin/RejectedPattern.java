package com.ctux.backport.time.mixin;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.CraftingJob;
import appeng.crafting.CraftingTreeNode;
import appeng.crafting.CraftingTreeProcess;
import com.ctux.backport.time.Recurrence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingTreeNode.class, remap = false)
public abstract class RejectedPattern {
    @Shadow private long missing;
    @Shadow @Final private IAEItemStack what;
    @Shadow @Final private java.util.ArrayList<CraftingTreeProcess> nodes;
    @Unique private boolean ctuxRejected;

    @Redirect(
            method = "<init>",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/crafting/CraftingTreeProcess;notRecursive(Lappeng/api/networking/crafting/ICraftingPatternDetails;)Z"))
    private boolean ctuxObserve(CraftingTreeProcess parent, ICraftingPatternDetails recipe) {
        boolean allowed = ((ProcessAccess) parent).ctuxAllowed(recipe);
        if (!allowed) ctuxRejected = true;
        return allowed;
    }

    // Only the final simulation contributes missing items. An alternative recipe may have
    // succeeded.
    @Inject(method = "dive", at = @At("HEAD"))
    private void ctuxMissing(CraftingJob job, CallbackInfo ci) {
        if (ctuxRejected && missing > 0 && nodes.isEmpty()) ((Recurrence) job).ctuxLoop(what);
    }
}
