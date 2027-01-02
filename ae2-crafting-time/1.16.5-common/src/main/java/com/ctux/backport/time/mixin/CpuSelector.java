package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftingStatusScreen;
import com.ctux.backport.time.TimeDisplay;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingStatusScreen.class, remap = false)
public abstract class CpuSelector extends Screen {
    @Shadow @Final private Button selectCPU;
    @Unique private Button ctuxCpuOrder;

    protected CpuSelector(Component title) {
        super(title);
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"), require = 0)
    private void ctuxControls(CallbackInfo ci) {
        if (ctuxCpuOrder == null || !buttons.contains(ctuxCpuOrder))
            ctuxCpuOrder =
                    addButton(
                            new Button(
                                    0,
                                    0,
                                    60,
                                    20,
                                    TimeDisplay.cpuLabel(),
                                    b -> TimeDisplay.cycleCpuOrder()));
        ctuxCpuOrder.x = selectCPU.x;
        ctuxCpuOrder.y = selectCPU.y + 26;
        ctuxCpuOrder.setMessage(TimeDisplay.cpuLabel());
        ctuxCpuOrder.visible = selectCPU.visible && TimeDisplay.cpuSortable();
        var total = TimeDisplay.cpuTotal();
        if (total != null) {
            var label = selectCPU.getMessage().copy().append(" · ").append(total);
            if (font.width(label) <= selectCPU.getWidth() - 6) selectCPU.setMessage(label);
        }
    }

    @Inject(method = "selectNextCpu", at = @At("HEAD"), cancellable = true, require = 0)
    private void ctuxNext(CallbackInfo ci) {
        if (TimeDisplay.chooseCpu(((CraftingStatusScreen) (Object) this).isHandlingRightClick()))
            ci.cancel();
    }
}
