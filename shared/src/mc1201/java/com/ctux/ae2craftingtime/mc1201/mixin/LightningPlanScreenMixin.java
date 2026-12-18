package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.ae2craftingtime.mc1201.PlanPresentation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.client.crafting.AE2LtCraftConfirmScreen", remap = false)
public abstract class LightningPlanScreenMixin {
    @ModifyExpressionValue(method = "drawFG", at = @At(value = "INVOKE",
            target = "Lappeng/menu/me/crafting/CraftingPlanSummary;getEntries()Ljava/util/List;"), require = 0)
    private List<CraftingPlanSummaryEntry> ae2craftingtime$sortLightningPlan(List<CraftingPlanSummaryEntry> entries) {
        return this instanceof PlanPresentation plan ? plan.ae2craftingtime$sortedEntries(entries) : entries;
    }

    @Inject(method = "drawFG", at = @At("RETURN"), require = 0)
    private void ae2craftingtime$lightningTotal(GuiGraphics graphics, int x, int y, int mouseX, int mouseY,
            CallbackInfo ci) {
        if (this instanceof PlanPresentation plan) plan.ae2craftingtime$renderTotal(graphics);
    }
}
