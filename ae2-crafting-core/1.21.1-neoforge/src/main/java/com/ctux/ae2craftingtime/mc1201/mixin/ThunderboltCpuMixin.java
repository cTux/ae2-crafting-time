package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.networking.energy.IEnergyService;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;
import com.ctux.ae2craftingtime.core.ThunderboltDispatch;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CraftingCpuLogic.class, remap = false)
public abstract class ThunderboltCpuMixin {
    @Shadow @Final private CraftingCPUCluster cluster;

    @WrapOperation(
            method = "tickCraftingLogic",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/crafting/execution/CraftingCpuLogic;executeCrafting(ILappeng/me/service/CraftingService;"
                                            + "Lappeng/api/networking/energy/IEnergyService;Lnet/minecraft/world/level/Level;)I"))
    private int ae2craftingtime$batchScope(
            CraftingCpuLogic logic,
            int ops,
            CraftingService crafting,
            IEnergyService energy,
            Level level,
            Operation<Integer> original) {
        var link = logic.getLastLink();
        return new ThunderboltDispatch(link == null ? null : link.getCraftingID(), cluster)
                .execute(() -> original.call(logic, ops, crafting, energy, level));
    }
}
