package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.mc1201.OptionsBaseScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Leave the world visible in game. Core applies the same tint over both scenes. */
abstract class SettingsBackground extends OptionsBaseScreen {
    static final int INPUT_OUTSET = 0;

    SettingsBackground(Component title) { super(title); }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) renderPanorama(graphics, delta);
    }
}
