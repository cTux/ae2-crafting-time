package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.config.LockCraftingMode;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.networking.IManagedGridNode;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternProviderLogic;
import com.ctux.ae2craftingtime.mc1201.ProviderDispatchContext;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Observes the pinned ExpandedAE overwrite without replacing or repeating its dispatch. */
@Mixin(value = PatternProviderLogic.class, priority = 1002)
public abstract class ExpandedPatternProviderLogic1201Mixin {
    @WrapOperation(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lappeng/api/networking/IManagedGridNode;isActive()Z"),
            remap = false)
    private boolean ae2craftingtime$activity(
            IManagedGridNode managedNode, Operation<Boolean> original) {
        var active = original.call(managedNode);
        var node = managedNode.getNode();
        ProviderDispatchContext.activity(
                this,
                active,
                node != null,
                node != null && node.isPowered(),
                node != null && node.hasGridBooted(),
                node != null && node.meetsChannelRequirements());
        return active;
    }

    @Redirect(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/helpers/patternprovider/PatternProviderLogic;getCraftingLockedReason()Lappeng/api/config/LockCraftingMode;"),
            remap = false)
    private LockCraftingMode ae2craftingtime$lock(PatternProviderLogic provider) {
        var reason = provider.getCraftingLockedReason();
        ProviderDispatchContext.lock(provider, reason);
        return reason;
    }

    @Redirect(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/api/implementations/blockentities/ICraftingMachine;acceptsPlans()Z"),
            remap = false)
    private boolean ae2craftingtime$dedicated(ICraftingMachine machine) {
        var accepts = machine.acceptsPlans();
        ProviderDispatchContext.dedicated(this, accepts);
        return accepts;
    }

    @Redirect(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/api/implementations/blockentities/ICraftingMachine;pushPattern"),
            remap = false)
    private boolean ae2craftingtime$dedicatedResult(
            ICraftingMachine machine,
            IPatternDetails pattern,
            KeyCounter[] input,
            Direction direction) {
        var accepted = machine.pushPattern(pattern, input, direction);
        ProviderDispatchContext.dedicatedResult(this, accepted);
        return accepted;
    }

    @ModifyExpressionValue(
            method = "pushPattern",
            at = @At(value = "INVOKE", target = "Ljava/util/ArrayList;add(Ljava/lang/Object;)Z"),
            remap = false)
    private boolean ae2craftingtime$target(boolean added) {
        ProviderDispatchContext.target(this, added);
        return added;
    }

    @ModifyExpressionValue(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/helpers/patternprovider/PatternProviderLogic;expandedae$adapterAcceptsAll(Llu/kolja/expandedae/helper/patternprovider/PatternProviderTarget;[Lappeng/api/stacks/KeyCounter;)Z"),
            remap = false,
            require = 3)
    private boolean ae2craftingtime$inputs(boolean accepts) {
        ProviderDispatchContext.acceptsInputs(this, accepts);
        return accepts;
    }

    @ModifyExpressionValue(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Llu/kolja/expandedae/helper/patternprovider/PatternProviderTarget;onlyHasPatternInput(Ljava/util/Set;)Z"),
            remap = false)
    private boolean ae2craftingtime$onlyPatternInput(boolean allowed) {
        ProviderDispatchContext.blocked(!allowed);
        return allowed;
    }

    @ModifyExpressionValue(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Llu/kolja/expandedae/helper/patternprovider/PatternProviderTarget;containsPatternInput(Ljava/util/Set;)Z"),
            remap = false)
    private boolean ae2craftingtime$containsPatternInput(boolean blocked) {
        ProviderDispatchContext.blocked(blocked);
        return blocked;
    }
}
