package com.ctux.monitor;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MonitorLayoutTest {
    private static int hit(int page, int total, int rows, int x, int y) {
        return MonitorLayout.hit(page, total, rows, x, y, row -> true);
    }

    @Test void onlyLocatedRowsAcceptClicksAcrossTheirEntireWidth() {
        for (int x = 6; x < 286; x++) {
            assertEquals(85, hit(8, 100, 10, x, 35 + 5 * 18));
            assertEquals(-1, MonitorLayout.hit(8, 100, 10, x, 35 + 5 * 18, row -> row != 5));
        }
        assertEquals(86, MonitorLayout.hit(8, 100, 10, 274, 35 + 6 * 18, row -> row != 5));
    }

    @Test void everyRowMapsToItsDisplayedIndex() {
        for (int page = 0; page < 10; page++) {
            for (int row = 0; row < 10; row++) {
                assertEquals(10 * page + row, hit(page, 100, 10, 12, 35 + row * 18));
                assertEquals(10 * page + row, hit(page, 100, 10, 281, 52 + row * 18));
            }
            assertEquals(page == 0 ? -1 : 103, hit(page, 100, 10, 12, 220));
            assertEquals(page == 9 ? -1 : 104, hit(page, 100, 10, 278, 220));
        }
        assertEquals(-1, hit(0, 0, 0, 12, 35));
        assertEquals(-1, hit(1, 11, 1, 12, 53));
        assertEquals(-1, hit(0, 10, 10, 140, 220));
    }

    @Test void tabsAndMargins() {
        for (int i = 0; i < 3; i++) {
            assertEquals(100 + i, hit(0, 0, 0, 10 + 25 * i, 0));
            assertEquals(-1, hit(0, 0, 0, 33 + 25 * i, 16));
        }
        for (int[] point : new int[][] {{9, 3}, {85, 4}, {5, 52}, {286, 52}, {20, -1}, {20, 230}, {20, 17}})
            assertEquals(-1, hit(0, 100, 10, point[0], point[1]));
    }
}
