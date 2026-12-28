package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class UiPrimitivesTest {
    @Test void settingsPanesAlignAndKeepTheFooterFixedWhenListsOverflow() {
        var layout = UiPrimitives.SettingsLayout.fit(640, 360, 3, 20);
        assertEquals(105, layout.frame());
        assertEquals(430, layout.width());
        assertEquals(47, layout.top());
        assertEquals(284, layout.footer());
        var groups = layout.groups();
        var rows = layout.rows();
        assertEquals(100, groups.width());
        assertEquals(groups.x() + groups.width() + 8, rows.x());
        assertEquals(527, rows.x() + rows.width());
        assertEquals(3, groups.endExclusive(0));
        assertEquals(8, rows.endExclusive(-1));
        assertEquals(20, rows.endExclusive(99));
        assertEquals(groups.rowY(0, 0), rows.rowY(99, 12));
        assertEquals(layout.footer() - 17, rows.rowY(12, 19) + rows.stride());
        assertEquals(layout.footer(), UiPrimitives.SettingsLayout.fit(640, 360, 50, 0).footer());
    }

    @Test void smallSettingsWindowKeepsOneRowAndHandlesEmptyCategories() {
        var layout = UiPrimitives.SettingsLayout.fit(320, 100, 0, 2);
        assertEquals(4, layout.frame());
        assertEquals(78, layout.groups().width());
        assertEquals(0, layout.groups().endExclusive(0));
        assertEquals(1, layout.rows().capacity());
        assertEquals(2, layout.rows().endExclusive(1));
        assertEquals(layout.rows().y(), layout.rows().rowY(1, 1));
    }

    @Test void scrollBoundsAndDragMatchTheDrawnThumb() {
        var boxes = new ArrayList<Box>();
        UiPrimitives.Canvas canvas = (x,y,w,h,c) -> boxes.add(new Box(x,y,w,h,c));
        var list = new UiPrimitives.Scroll(20, 30, 100, 8, 14, 24);
        assertEquals(90, list.contentWidth());
        assertEquals(1, list.wheel(0, -0.1));
        assertEquals(0, list.wheel(1, 2));
        assertEquals(6, list.wheel(5, -4));
        assertEquals(3, list.grab(1, list.top(1) + 3));
        assertEquals(list.thumb() / 2, list.grab(6, 30));
        assertEquals(list.thumb() / 2, list.grab(0, 30 + list.thumb()));
        assertTrue(list.over(20, 30));
        assertFalse(list.over(120, 30));
        assertFalse(list.track(112, 30));
        assertTrue(list.track(113, 30));
        assertEquals(0, list.drag(-100));
        assertEquals(6, list.drag(400));
        for (int i = 0; i <= 6; i++) assertEquals(i, list.drag(list.top(i)));
        list.draw(canvas, 6);
        assertEquals(new Box(113, 30, 7, 188, 0xff172330), boxes.get(0));
        assertEquals(218, boxes.get(1).y() + boxes.get(1).height());
        var empty = new UiPrimitives.Scroll(20, 30, 100, 8, 0, 24);
        empty.draw(canvas, 1);
        assertEquals(2, boxes.size());
        assertFalse(empty.track(113, 30));
        assertEquals(100, empty.contentWidth());
        assertEquals(10, new UiPrimitives.Scroll(0, 0, 90, 4, 500, 24).thumb());
    }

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

    @Test void onlySelectedTabsCoverThePanelBorder() {
        int[][] pixels = new int[22][32];
        UiPrimitives.Canvas canvas = (x, y, w, h, color) -> {
            for (int line = y; line < y + h; line++)
                java.util.Arrays.fill(pixels[line], x, x + w, color);
        };
        for (int edge : new int[] {17, 19}) {
            UiPrimitives.panel(canvas, 0, edge, 32, 3, 0xff63ddff, 0xff080b10);
            UiPrimitives.tab(canvas, 1, 0, 8, edge, true, true);
            UiPrimitives.tab(canvas, 11, 0, 8, edge, false, false);
            UiPrimitives.tab(canvas, 21, 0, 8, edge, false, true);
            assertEquals(0xff63ddff, pixels[0][1]);
            assertEquals(0xff475668, pixels[0][11]);
            assertEquals(0xfff4faff, pixels[0][21]);
            assertEquals(0xff0b121a, pixels[edge - 1][14]);
            assertEquals(0xff182735, pixels[edge - 1][24]);
            for (int x = 0; x < 32; x++)
                assertEquals(x > 1 && x < 8 ? 0xff123345 : 0xff63ddff, pixels[edge][x]);
            assertEquals(0xff080b10, pixels[edge + 1][4]);
        }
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

    @Test void everyEdgeOfTabsRowsAndPagesIsHitTested() {
        for (int x : new int[] {9, 10, 11, 12})
            for (int y : new int[] {9, 10, 11, 12})
                assertEquals(x >= 10 && x < 12 && y >= 10 && y < 12,
                        UiPrimitives.contains(x, y, 10, 10, 2, 2));
        for (int[] point : new int[][] {{10, -1}, {10, 17}, {9, 0}, {85, 0}})
            assertEquals(-1, UiPrimitives.tabAt(point[0], point[1], 10, 0, 25, 23, 3, 17));
        assertEquals(0, UiPrimitives.tabAt(32, 0, 10, 0, 25, 23, 3, 17));
        assertEquals(-1, UiPrimitives.tabAt(34, 0, 10, 0, 25, 23, 3, 17));
        assertEquals(-1, UiPrimitives.rowAt(5, 53, 6, 35, 280, 18, 3, row -> true));
        assertEquals(2, UiPrimitives.rowAt(6, 71, 6, 35, 280, 18, 3, row -> true));
        assertEquals(-1, UiPrimitives.rowAt(6, 71, 6, 35, 280, 18, 3, row -> row != 2));
        assertEquals(0, UiPrimitives.pageAt(9, 218, 292, 230, 1, 30, 10));
        assertEquals(0, UiPrimitives.pageAt(13, 218, 292, 230, 0, 30, 10));
        assertEquals(0, UiPrimitives.pageAt(280, 218, 292, 230, 0, 10, 10));
        assertEquals(0, UiPrimitives.pageAt(150, 210, 292, 230, 1, 30, 10));
        assertEquals(2, UiPrimitives.rowsPerPage(145, 145, 28));

        var boxes = new ArrayList<Box>();
        UiPrimitives.Canvas canvas = (x, y, width, height, color) ->
                boxes.add(new Box(x, y, width, height, color));
        UiPrimitives.row(canvas, 4, 5, 100, 20, 7, false, 8, 2);
        assertEquals(java.util.List.of(new Box(4, 5, 100, 20, 7)), boxes);
    }
}
