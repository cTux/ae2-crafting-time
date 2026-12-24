package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.IssueHistory.Filter;
import com.ctux.ae2craftingtime.core.UiPrimitives;

final class MonitorLayout {
    static final int WIDTH = 292, HEIGHT = 230;
    static final int ROW_INSET = 6;
    static final int TAB_WIDTH = 88, TAB_STRIDE = 92;
    static final java.util.List<Filter> TABS = java.util.List.of(Filter.ACTIVE, Filter.RESOLVED, Filter.ALL);

    static int hit(int page, int total, int rows, int x, int y, java.util.function.IntPredicate located) {
        int tab = UiPrimitives.tabAt(x, y, 10, 0, TAB_STRIDE, TAB_WIDTH, TABS.size(), 17);
        if (tab >= 0) return 100 + TABS.get(tab).ordinal();
        int move = UiPrimitives.pageAt(x, y, WIDTH, HEIGHT, page, total, 10);
        if (move != 0) return move < 0 ? 103 : 104;
        int row = UiPrimitives.rowAt(x, y, ROW_INSET, 35, WIDTH - ROW_INSET * 2, 18, rows, located);
        if (row >= 0) return page * 10 + row;
        return -1;
    }

    private MonitorLayout() {}
}
