package com.ctux.monitor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class MonitorScreen extends AbstractContainerScreen<MonitorMenu> implements MonitorView.Canvas {
    private net.minecraft.client.gui.GuiGraphicsExtractor graphics;

    public MonitorScreen(MonitorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, MonitorView.WIDTH, MonitorView.HEIGHT);
    }

    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int x, int y, float delta) {
        graphics = g;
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
        int action = MonitorView.hit(menu, x, y);
        if (action < 0) return false;
        var client = net.minecraft.client.Minecraft.getInstance();
        client.gameMode.handleInventoryButtonClick(client.player.containerMenu.containerId, action);
        return true;
    }
}
