package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.mc1201.OptionsBaseScreen;
import net.minecraft.network.chat.Component;

abstract class ScrollingScreen extends OptionsBaseScreen {
    ScrollingScreen(Component title) { super(title); }
    abstract boolean pressTrack(double x, double y, int button);
    abstract boolean dragTrack(double y);
    abstract void releaseTrack();

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        return pressTrack(event.x(), event.y(), event.button()) || super.mouseClicked(event, twice);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        return dragTrack(event.y()) || super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        releaseTrack();
        return super.mouseReleased(event);
    }
}
