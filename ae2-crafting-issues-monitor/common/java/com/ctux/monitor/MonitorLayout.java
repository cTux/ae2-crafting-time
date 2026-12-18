package com.ctux.monitor;

final class MonitorLayout {
    static final int WIDTH = 292, HEIGHT = 230;

    public static int hit(int page, int total, int rows, int x, int y) {
        if (y >= 0 && y < 17 && x >= 10 && x < 85 && (x - 10) % 25 < 23) return 100 + (x - 10) / 25;
        if (x < 10 || x >= WIDTH - 10) return -1;
        if (y >= 215 && y < HEIGHT) {
            if (x < 38 && page > 0) return 103;
            if (x > WIDTH - 38 && total > (page + 1) * 10) return 104;
        }
        if (y >= 35 && y < 35 + rows * 18) return page * 10 + (y - 35) / 18;
        return -1;
    }

    private MonitorLayout() {}
}
