package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.container.me.crafting.CraftingPlanSummary;
import appeng.container.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.backport.time.TimeDisplay;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftConfirmScreen.class, remap = false)
public abstract class PlanOrder extends Screen {
    @Shadow @Final private Button start;

    protected PlanOrder(Component title) {
        super(title);
    }

    @Unique private Button ctuxOrder;

    @Redirect(
            method = "drawFG",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/container/me/crafting/CraftingPlanSummary;getEntries()Ljava/util/List;"),
            require = 0)
    private List<CraftingPlanSummaryEntry> ctuxEntries(CraftingPlanSummary table) {
        return TimeDisplay.sorted(
                table.getEntries(), true, e -> e.getItem(), e -> e.getCraftAmount());
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"), require = 0)
    private void ctuxSort(CallbackInfo ci) {
        if (ctuxOrder == null || !buttons.contains(ctuxOrder))
            ctuxOrder =
                    addButton(
                            new Button(
                                    0,
                                    0,
                                    50,
                                    20,
                                    TimeDisplay.sortLabel(true),
                                    b -> TimeDisplay.cycle(true)));
        ctuxOrder.x = start.x - 54;
        ctuxOrder.y = start.y;
        ctuxOrder.visible = start.visible && TimeDisplay.sortable(true);
        ctuxOrder.setMessage(TimeDisplay.sortLabel(true));
    }
}
