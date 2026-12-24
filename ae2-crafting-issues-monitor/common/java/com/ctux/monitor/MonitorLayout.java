package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.UiPrimitives;

final class MonitorLayout {
    static final int WIDTH = 292, HEIGHT = 230;
    static final int ROW_INSET = 6;

    static final int SCROLL = 103;

    static UiPrimitives.Scroll scroll(int total) {
        return new UiPrimitives.Scroll(ROW_INSET, 35, WIDTH - ROW_INSET * 2, 10, total, 18);
    }

    static int hit(int offset, int total, int rows, int x, int y, java.util.function.IntPredicate located) {
        int tab = UiPrimitives.tabAt(x, y, 10, 0, 25, 23, 3, 17);
        if (tab >= 0) return 100 + tab;
        var list = scroll(total);
        int row = UiPrimitives.rowAt(x, y, list.x(), list.y(), list.contentWidth(), list.stride(), rows, located);
        if (row >= 0) return offset + row;
        return -1;
    }

    private MonitorLayout() {}
}
