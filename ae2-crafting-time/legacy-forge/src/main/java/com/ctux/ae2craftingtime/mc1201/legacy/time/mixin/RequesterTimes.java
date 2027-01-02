package com.ctux.ae2craftingtime.mc1201.legacy.time.mixin;

import appeng.client.gui.widgets.Scrollbar;
import com.almostreliable.merequester.requester.Requests;
import com.ctux.ae2craftingtime.mc1201.legacy.time.RateMenu;
import com.ctux.ae2craftingtime.mc1201.legacy.time.RequesterKey;
import com.ctux.ae2craftingtime.mc1201.legacy.time.TimeDisplay;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
        targets = "com.almostreliable.merequester.client.abstraction.AbstractRequesterScreen",
        remap = false)
abstract class RequesterTimes {
    @Shadow @Final protected ArrayList<Object> lines;
    @Shadow @Final private Scrollbar scrollbar;
    @Shadow protected int rowAmount;

    @Inject(method = "drawFG", at = @At("TAIL"), require = 0)
    private void craftingTimes(
            PoseStack pose, int x, int y, int mouseX, int mouseY, CallbackInfo ci) {
        var screen = (AbstractContainerScreen<?>) (Object) this;
        if (!(screen.getMenu() instanceof RateMenu menu) || menu.outputRates() == null) return;
        var font = Minecraft.getInstance().font;
        long total = 0;
        boolean known = true;
        for (var line : lines) {
            if (line instanceof Requests.Request request
                    && RequesterKey.of(request) != null
                    && request.getState()) {
                var seconds =
                        menu.outputRates().seconds(RequesterKey.of(request), request.getAmount());
                if (seconds < 0) known = false;
                else total += seconds;
            }
        }
        if (total > 0 || !known) {
            var label = TimeDisplay.label(known ? total : -1);
            font.drawShadow(
                    pose,
                    label,
                    (TimeDisplay.width(screen) - font.width(label)) / 2f,
                    -11,
                    0xFFFFFF);
        }
        int first = scrollbar.getCurrentScroll();
        for (int row = 0; row < rowAmount && first + row < lines.size(); row++) {
            if (lines.get(first + row) instanceof Requests.Request request
                    && RequesterKey.of(request) != null) {
                var label =
                        TimeDisplay.label(
                                menu.outputRates()
                                        .seconds(RequesterKey.of(request), request.getAmount()));
                int left = -font.width(label) - 3;
                if (TimeDisplay.left(screen) + left >= 0)
                    font.drawShadow(pose, label, left, 24 + row * 19, 0xFFFFFF);
            }
        }
    }
}
