package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.ae2craftingtime.mc1201.PlanEntryText;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.client.crafting.AE2LtCraftConfirmTableRenderer", remap = false)
public abstract class LightningPlanTableMixin {
    @WrapMethod(method = "getEntryDescription", require = 0, remap = false)
    private List<Component> ae2craftingtime$appendVisibleTimeToCraft(CraftingPlanSummaryEntry entry,
            Operation<List<Component>> original) {
        return PlanEntryText.description(entry, original.call(entry));
    }

    @WrapMethod(method = "getEntryTooltip", require = 0, remap = false)
    private List<Component> ae2craftingtime$appendTooltipTimeToCraft(CraftingPlanSummaryEntry entry,
            Operation<List<Component>> original) {
        return PlanEntryText.tooltip(entry, original.call(entry));
    }
}
