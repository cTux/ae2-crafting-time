package com.ctux.monitor;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MonitorTabsTest {
    private static int hit(int page, int total, int rows, int x, int y) {
        return MonitorLayout.hit(page, total, rows, x, y, row -> true);
    }

    @Test void tabsAndMargins() {
        int[] actions = {101, 102, 100};
        for (int i = 0; i < 3; i++) {
            assertEquals(actions[i], hit(0, 0, 0, 10 + 92 * i, 0));
            assertEquals(actions[i], hit(0, 0, 0, 97 + 92 * i, 16));
            assertEquals(-1, hit(0, 0, 0, 98 + 92 * i, 16));
        }
        for (int[] point : new int[][] {{9, 3}, {282, 4}, {5, 52}, {286, 52}, {20, -1}, {20, 230}, {20, 17}})
            assertEquals(-1, hit(0, 100, 10, point[0], point[1]));
    }
}
