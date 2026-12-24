package com.ctux.monitor;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MonitorLayoutTest {
    private static int hit(int offset, int total, int rows, int x, int y) {
        return MonitorLayout.hit(offset, total, rows, x, y, row -> true);
    }

    @Test void onlyLocatedRowsAcceptClicksAcrossTheirEntireWidth() {
        for (int x = 6; x < 276; x++) {
            assertEquals(85, hit(80, 100, 10, x, 35 + 5 * 18));
            assertEquals(-1, MonitorLayout.hit(80, 100, 10, x, 35 + 5 * 18, row -> row != 5));
        }
        assertEquals(86, MonitorLayout.hit(80, 100, 10, 274, 35 + 6 * 18, row -> row != 5));
    }

    @Test void everyRowMapsToItsDisplayedIndex() {
        for (int offset = 0; offset <= 90; offset++) {
            for (int row = 0; row < 10; row++) {
                assertEquals(offset + row, hit(offset, 100, 10, 12, 35 + row * 18));
                assertEquals(offset + row, hit(offset, 100, 10, 275, 52 + row * 18));
            }
            assertEquals(-1, hit(offset, 100, 10, 282, 42));
            assertEquals(-1, hit(offset, 100, 10, 12, 220));
            assertEquals(-1, hit(offset, 100, 10, 278, 220));
        }
        assertEquals(-1, hit(0, 0, 0, 12, 35));
        assertEquals(-1, hit(1, 11, 1, 12, 53));
        assertEquals(-1, hit(0, 10, 10, 140, 220));
    }
}
