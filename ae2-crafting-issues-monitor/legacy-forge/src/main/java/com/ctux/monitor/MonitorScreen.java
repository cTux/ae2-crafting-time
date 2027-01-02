package com.ctux.monitor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class MonitorScreen extends AbstractContainerScreen<MonitorMenu>
        implements MonitorView.Canvas {
    private com.mojang.blaze3d.vertex.PoseStack graphics;

    private final MonitorView view;

    public MonitorScreen(MonitorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        view = new MonitorView(menu);
        imageWidth = MonitorView.WIDTH;
        imageHeight = MonitorView.HEIGHT;
    }

    @Override
    public void render(com.mojang.blaze3d.vertex.PoseStack g, int x, int y, float delta) {
        graphics = g;
        fill(g, 0, 0, width, height, com.ctux.ae2craftingtime.core.UiPrimitives.WINDOW_OVERLAY);
        MonitorView.draw(this, menu, x - leftPos, y - topPos);
        var tooltip = MonitorView.hoveredIcon(menu, x - leftPos, y - topPos);
        if (!tooltip.isEmpty()) renderTooltip(g, tooltip, x, y);
        graphics = null;
    }

    @Override
    protected void renderBg(com.mojang.blaze3d.vertex.PoseStack g, float delta, int x, int y) {}

    @Override
    public void box(int x, int y, int w, int h, int color) {
        fill(graphics, leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, color);
    }

    @Override
    public void text(String value, int x, int y, int color, int max) {
        font.draw(graphics, font.plainSubstrByWidth(value, max), leftPos + x, topPos + y, color);
    }

    @Override
    public void icon(ItemStack item, int x, int y) {
        itemRenderer.renderAndDecorateItem(item, leftPos + x, topPos + y);
    }

    @Override
    public void dimIcon(int x, int y) {
        // Legacy item rendering writes depth above ordinary GUI fills.
        graphics.pushPose();
        graphics.translate(0, 0, 250);
        MonitorView.Canvas.super.dimIcon(x, y);
        graphics.popPose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {

        return button == 0 && press((int) x - leftPos, (int) y - topPos);
    }

    public boolean press(int x, int y) {
        return view.press(x, y);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        return view.wheel((int) x - leftPos, (int) y - topPos, delta);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return button == 0 && view.drag((int) y - topPos);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return button == 0 && view.release();
    }
}
