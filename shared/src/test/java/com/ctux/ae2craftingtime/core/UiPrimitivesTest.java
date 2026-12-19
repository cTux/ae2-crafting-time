package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class UiPrimitivesTest {
    private record Box(int x, int y, int width, int height, int color) { }

    @Test void centeredRowsAndHitBoxesShareGuiUnitBounds() {
        assertEquals(4, UiPrimitives.centeredLeft(427, 430));
        assertEquals(212, UiPrimitives.centeredLeft(854, 430));
        assertEquals(3, UiPrimitives.rowsPerPage(240, 145, 28));
        assertTrue(UiPrimitives.contains(10, 10, 10, 10, 2, 2));
        assertFalse(UiPrimitives.contains(12, 10, 10, 10, 2, 2));
        assertEquals(0, UiPrimitives.tabAt(10, 0, 10, 0, 25, 23, 3, 17));
        assertEquals(-1, UiPrimitives.tabAt(33, 0, 10, 0, 25, 23, 3, 17));
        assertEquals(2, UiPrimitives.tabAt(60, 16, 10, 0, 25, 23, 3, 17));
        assertEquals(-1, UiPrimitives.tabAt(60, 17, 10, 0, 25, 23, 3, 17));
        assertEquals(1, UiPrimitives.rowAt(6, 53, 6, 35, 280, 18, 3, row -> row != 0));
        assertEquals(-1, UiPrimitives.rowAt(6, 35, 6, 35, 280, 18, 3, row -> row != 0));
        assertEquals(-1, UiPrimitives.pageAt(13, 218, 292, 230, 1, 30, 10));
        assertEquals(1, UiPrimitives.pageAt(280, 218, 292, 230, 0, 30, 10));
        assertEquals(0, UiPrimitives.pageAt(150, 218, 292, 230, 0, 30, 10));
    }

    @Test void monitorPanelTabRowAndSpriteKeepTheirPixels() {
        var boxes = new ArrayList<Box>();
        UiPrimitives.Canvas canvas = (x, y, width, height, color) ->
                boxes.add(new Box(x, y, width, height, color));
        UiPrimitives.panel(canvas, 0, 17, 292, 213, 1, 2);
        UiPrimitives.tab(canvas, 10, 0, 23, 17, 3, 4);
        UiPrimitives.row(canvas, 10, 35, 272, 17, 5, true, 6, -4);
        UiPrimitives.sprite(canvas, new String[] {".#++*.."}, 5, 6, 7, 8, 9);
        assertEquals(new Box(0, 17, 292, 213, 1), boxes.get(0));
        assertEquals(new Box(1, 18, 290, 211, 2), boxes.get(1));
        assertEquals(new Box(11, 1, 21, 16, 4), boxes.get(3));
        assertEquals(new Box(6, 35, 2, 17, 6), boxes.get(5));
        assertEquals(new Box(284, 35, 2, 17, 6), boxes.get(6));
        assertEquals(new Box(6, 6, 1, 1, 7), boxes.get(7));
        assertEquals(new Box(7, 6, 2, 1, 8), boxes.get(8));
        assertEquals(new Box(9, 6, 1, 1, 9), boxes.get(9));
    }
}
