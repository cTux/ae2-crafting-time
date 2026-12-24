package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.core.UiPrimitives;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** Native focus, narration and tooltips with Core's panel and text-tab appearance. */
final class SettingsButton extends CoreButton {
    interface Text { void draw(Font font, String text, int x, int y, int color); }
    enum Style { TAB, BUTTON, ROW, CAPTION, STATUS }
    private final Style style;
    private final boolean selected;
    private final Component caption;

    SettingsButton(int x, int y, int w, Component label, OnPress press, Style style,
            boolean selected, Component caption) {
        super(x, y, w, style == Style.STATUS ? 15 : 20, label, press);
        this.style = style;
        this.selected = selected;
        this.caption = caption;
    }

    @Override void paint(UiPrimitives.Canvas canvas, Text text) {
        Font font = Minecraft.getInstance().font;
        int x = getX(), y = getY(), w = getWidth();
        boolean hover = active && isHoveredOrFocused();
        int blue = 0xff63ddff, white = 0xfff4faff, muted = 0xffafbbca;
        if (style == Style.STATUS) {
            String message = font.plainSubstrByWidth(getMessage().getString(), w - 4);
            text.draw(font, message, x + (w - font.width(message)) / 2, y + 3, muted);
            return;
        }
        int border = hover ? white : selected ? blue : 0xff475668;
        int fill = selected ? 0xff123345 : hover ? 0xff182735 : 0xff0b121a;
        int ink = selected ? blue : active ? white : muted;
        if (style == Style.ROW || style == Style.CAPTION) {
            UiPrimitives.row(canvas, x, y, w, 20, hover ? 0xff192b39 : 0xff101923, false, blue, 0);
            int valueWidth = Math.min(56, w / 3);
            String label = caption.getString();
            int room = w - 10 - (style == Style.ROW ? valueWidth : 0);
            String fit = font.width(label) <= room ? label : font.plainSubstrByWidth(label, room - 9) + "...";
            text.draw(font, fit, x + 5, y + 6, white);
            if (style == Style.CAPTION) return;
            x += w - valueWidth;
            w = valueWidth;
        }
        if (style == Style.TAB) UiPrimitives.tab(canvas, x, y, w, getHeight() - 1, selected, hover);
        else UiPrimitives.panel(canvas, x, y, w, 20, border, fill);
        String value = style == Style.ROW ? Component.translatable(selected ? "options.on" : "options.off").getString()
                : getMessage().getString();
        String fit = font.plainSubstrByWidth(value, w - 4);
        text.draw(font, fit, x + (w - font.width(fit)) / 2, y + 6, ink);
    }
}
