package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.mc1201.OptionsBaseScreen;
import net.minecraft.network.chat.Component;

abstract class ScrollingScreen extends OptionsBaseScreen {
    ScrollingScreen(Component title) { super(title); }
    abstract boolean pressTrack(double x, double y, int button);
    abstract boolean dragTrack(double y);
    abstract void releaseTrack();

    @Override public boolean mouseClicked(double x, double y, int button) {
        return pressTrack(x, y, button) || super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return dragTrack(y) || super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        releaseTrack();
        return super.mouseReleased(x, y, button);
    }
}
