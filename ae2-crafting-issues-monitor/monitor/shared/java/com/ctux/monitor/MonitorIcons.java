package com.ctux.monitor;

final class MonitorIcons {
    private static final int BLUE = 0xff63ddff;

    static void marker(MonitorView.Canvas c, int x, int y, boolean located) {
        if (located) {
            c.box(x - 2, y, 5, 1, BLUE);
            c.box(x, y - 2, 1, 5, BLUE);
        } else {
            int grey = 0xff8793a1;
            c.box(x, y - 3, 1, 1, grey);
            c.box(x - 1, y - 1, 2, 1, grey);
            c.box(x, y, 1, 3, grey);
            c.box(x - 1, y + 3, 3, 1, grey);
        }
    }

    private MonitorIcons() {}
}
