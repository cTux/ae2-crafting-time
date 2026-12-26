package com.ctux.split.core.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

abstract class CoreButton extends Button {
    CoreButton(int x, int y, int w, int h, Component label, OnPress press) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
        paint((x, y, w, h, color) -> g.fill(x, y, x + w, y + h, color),
                (font, text, x, y, color) -> g.text(font, text, x, y, color));
    }

    abstract void paint(com.ctux.ae2craftingtime.core.UiPrimitives.Canvas canvas, SettingsButton.Text text);
}
