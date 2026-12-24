package com.ctux.monitor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class MonitorScreen extends AbstractContainerScreen<MonitorMenu> implements MonitorView.Canvas {
    private net.minecraft.client.gui.GuiGraphicsExtractor graphics;

    private final MonitorView view;

    public MonitorScreen(MonitorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, MonitorView.WIDTH, MonitorView.HEIGHT);
        view = new MonitorView(menu);
    }

    // Screen extracts the vanilla background separately before the Core overlay.
    @Override public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int x, int y, float delta) {
        minecraft.gui.extractDeferredSubtitles();
    }

    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int x, int y, float delta) {
        graphics = g;
        g.fill(0, 0, width, height, com.ctux.ae2craftingtime.core.UiPrimitives.WINDOW_OVERLAY);
        MonitorView.draw(this, menu, x - leftPos, y - topPos);
        var tooltip = MonitorView.hoveredIcon(menu, x - leftPos, y - topPos);
        if (!tooltip.isEmpty()) g.setTooltipForNextFrame(font, tooltip, x, y);
        graphics = null;
    }

    @Override public void box(int x, int y, int w, int h, int color) {
        graphics.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, color);
    }

    @Override public void text(String value, int x, int y, int color, int max) {
        graphics.text(font, font.plainSubstrByWidth(value, max), leftPos + x, topPos + y, color);
    }

    @Override public void icon(ItemStack item, int x, int y) {
        graphics.item(item, leftPos + x, topPos + y);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        double x = event.x(), y = event.y(); int button = event.button();
        return button == 0 && press((int) x - leftPos, (int) y - topPos);
    }

    public boolean press(int x, int y) {
        return view.press(x, y);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        return view.wheel((int) x - leftPos, (int) y - topPos, delta);
    }

    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        return event.button() == 0 && view.drag((int) event.y() - topPos);
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        return event.button() == 0 && view.release();
    }
}
