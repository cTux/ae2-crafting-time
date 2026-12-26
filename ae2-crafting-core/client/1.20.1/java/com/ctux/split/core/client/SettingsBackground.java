package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.mc1201.OptionsBaseScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.network.chat.Component;

/** Leave the world visible in game. Core applies the same tint over both scenes. */
abstract class SettingsBackground extends OptionsBaseScreen {
    // 1.20.1 draws the EditBox border outside its widget bounds.
    static final int INPUT_OUTSET = 1;

    SettingsBackground(Component title) { super(title); }

    private static final PanoramaRenderer PANORAMA = new PanoramaRenderer(TitleScreen.CUBE_MAP);

    @Override public void renderBackground(GuiGraphics graphics) {
        if (minecraft.level == null) PANORAMA.render(minecraft.getDeltaFrameTime(), 1.0f);
    }
}
