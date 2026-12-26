package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.ae2craftingtime.mc1201.PlanEntryText;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import appeng.client.gui.me.crafting.CraftConfirmTableRenderer;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.mc1201.ClientOptionsRuntime;
import com.ctux.ae2craftingtime.mc1201.RecurrentPlanEntry;
import com.ctux.ae2craftingtime.mc1201.TtcText;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftConfirmTableRenderer.class)
public abstract class CraftConfirmTableRendererMixin {
    @WrapOperation(method = {"getEntryDescription", "getEntryTooltip"}, at = @At(value = "INVOKE",
            target = "Lappeng/core/localization/GuiText;text"), require = 0, remap = false)
    private net.minecraft.network.chat.MutableComponent ae2craftingtime$recurrentLabel(
            appeng.core.localization.GuiText text, Object[] arguments,
            Operation<net.minecraft.network.chat.MutableComponent> original, CraftingPlanSummaryEntry entry) {
        return text == appeng.core.localization.GuiText.Missing && entry.getMissingAmount() > 0
                && ((RecurrentPlanEntry) entry).ae2craftingtime$recurrent()
                && ClientOptionsRuntime.enabled(OptionFeature.RECURRENT_STATUS)
                ? TtcText.recurrent(arguments) : original.call(text, arguments);
    }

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
