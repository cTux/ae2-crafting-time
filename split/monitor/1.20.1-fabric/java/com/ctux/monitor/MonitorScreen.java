package com.ctux.monitor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class MonitorScreen extends AbstractContainerScreen<MonitorMenu> implements MonitorView.Canvas {
    private net.minecraft.client.gui.GuiGraphics graphics;

    public MonitorScreen(MonitorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = MonitorView.WIDTH;
        imageHeight = MonitorView.HEIGHT;
    }

    @Override public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float delta) {
        graphics = g;
        MonitorView.draw(this, menu, x - leftPos, y - topPos);
        var tooltip = MonitorView.hoveredIcon(menu, x - leftPos, y - topPos);
        if (!tooltip.isEmpty()) g.renderTooltip(font, tooltip, x, y);
        graphics = null;
    }
    @Override protected void renderBg(net.minecraft.client.gui.GuiGraphics g, float delta, int x, int y) {}

    @Override public void box(int x, int y, int w, int h, int color) {
        graphics.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, color);
    }

    @Override public void text(String value, int x, int y, int color, int max) {
        graphics.drawString(font, font.plainSubstrByWidth(value, max), leftPos + x, topPos + y, color);
    }

    @Override public void icon(ItemStack item, int x, int y) {
        graphics.renderItem(item, leftPos + x, topPos + y);
    }

    @Override public void dimIcon(int x, int y) {
        // Legacy item rendering writes depth above ordinary GUI fills.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 250);
        MonitorView.Canvas.super.dimIcon(x, y);
        graphics.pose().popPose();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {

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
