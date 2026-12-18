package com.ctux.monitor;

final class MonitorLayout {
    static final int WIDTH = 292, HEIGHT = 230;
    static final int ROW_INSET = 6;

    static int hit(int page, int total, int rows, int x, int y, java.util.function.IntPredicate located) {
        if (y >= 0 && y < 17 && x >= 10 && x < 85 && (x - 10) % 25 < 23) return 100 + (x - 10) / 25;
        if (y >= 215 && y < HEIGHT && x >= 10 && x < WIDTH - 10) {
            if (x < 38 && page > 0) return 103;
            if (x > WIDTH - 38 && total > (page + 1) * 10) return 104;
        }
        if (x >= ROW_INSET && x < WIDTH - ROW_INSET && y >= 35 && y < 35 + rows * 18) {
            int row = (y - 35) / 18;
            return located.test(row) ? page * 10 + row : -1;
        }
        return -1;
    }

    private MonitorLayout() {}
}
