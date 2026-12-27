package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.networking.IGrid;
import cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU;
import cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic;
import com.ctux.ae2craftingtime.mc1201.NeoEcoAccess;
import java.util.UUID;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic", remap = false)
public abstract class NeoEcoExecutionAccessMixin implements NeoEcoAccess {
    @Shadow @Final ECOCraftingCPU cpu;

    @Override
    public IGrid ae2craftingtime$currentGrid() {
        return cpu.getGrid();
    }

    @Override
    public UUID ae2craftingtime$jobId() {
        var link = ((ECOCraftingCPULogic) (Object) this).getLastLink();
        return link == null ? null : link.getCraftingID();
    }
}
