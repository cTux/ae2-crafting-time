package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.client.gui.widgets.Scrollbar;
import com.ctux.ae2craftingtime.core.RequesterTtcLayout;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.mc1201.ClientOptionsRuntime;
import com.ctux.ae2craftingtime.mc1201.RequesterTtc;
import com.ctux.ae2craftingtime.mc1201.TtcBadge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Map;

@Pseudo
@Mixin(targets = "com.almostreliable.merequester.client.abstraction.AbstractRequesterScreen", remap = false)
public abstract class MERequesterScreenMixin {
    @Unique
    private static final int AE2CRAFTINGTIME_LABEL_PADDING = 2;
    @Shadow
    @Final
    private static int GUI_HEADER_HEIGHT;

    @Shadow
    @Final
    private static int ROW_HEIGHT;

    @Shadow
    @Final
    protected ArrayList<Object> lines;

    @Shadow
    @Final
    private Scrollbar scrollbar;

    @Shadow
    protected int rowAmount;

    @Inject(method = "addSubWidget", at = @At("HEAD"), remap = false, require = 0)
    private void ae2craftingtime$reserveTtcSpace(String id, AbstractWidget widget,
            Map<String, AbstractWidget> subWidgets, CallbackInfo ci) {
        if (!ClientOptionsRuntime.enabled(OptionFeature.ME_REQUESTER)) return;
        var offset = RequesterTtcLayout.statusOffset(id);
        widget.setX(widget.getX() + offset);
        widget.setWidth(widget.getWidth() - offset);
    }

    @Inject(method = "drawFG", at = @At("RETURN"), remap = false, require = 0)
    private void ae2craftingtime$drawRequestTtc(GuiGraphicsExtractor guiGraphics, int offsetX, int offsetY, int mouseX,
            int mouseY, CallbackInfo ci) {
        RequesterTtc.draw(lines, scrollbar.getCurrentScroll(), rowAmount, GUI_HEADER_HEIGHT, ROW_HEIGHT,
                (x, y, label, color, alignment, scale, padding) ->
                        ae2craftingtime$drawBadge(guiGraphics, x, y, label, color, alignment, scale, padding));
    }

    @Unique
    private static void ae2craftingtime$drawBadge(GuiGraphicsExtractor guiGraphics, int anchorX, int top, Component label,
            int color, float horizontalAlignment, float scale, int verticalPadding) {
        var font = Minecraft.getInstance().font;
        var scaledTextWidth = font.width(label) * scale;
        var labelWidth = (int) Math.ceil(scaledTextWidth) + AE2CRAFTINGTIME_LABEL_PADDING * 2;
        var labelHeight = (int) Math.ceil(font.lineHeight * scale) + verticalPadding * 2;
        var labelLeft = anchorX - labelWidth * horizontalAlignment;
        var textX = (int) ((labelLeft + AE2CRAFTINGTIME_LABEL_PADDING) / scale);
        var textY = (int) ((top + verticalPadding) / scale);
        var pose = guiGraphics.pose();

        TtcBadge.fillRoundedRect(guiGraphics, (int) Math.floor(labelLeft), top,
                (int) Math.ceil(labelLeft + labelWidth), top + labelHeight, TtcBadge.BACKGROUND);
        pose.pushMatrix();
        pose.scale(scale, scale);
        if (!ClientOptionsRuntime.current().badgeBackground()) {
            color = 0x404040;
            label = label.copy().withStyle(style -> style.withColor(0x404040));
        }
        guiGraphics.text(font, label, textX, textY, 0xFF000000 | color, ClientOptionsRuntime.textShadow());
        pose.popMatrix();
    }
}
