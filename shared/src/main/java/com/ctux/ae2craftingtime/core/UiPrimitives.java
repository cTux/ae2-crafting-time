package com.ctux.ae2craftingtime.core;

import java.util.function.IntPredicate;

/** Shared GUI-unit geometry and small canvas primitives for settings and monitor. */
public final class UiPrimitives {
    public interface Canvas { void box(int x, int y, int width, int height, int color); }
    public static int centeredLeft(int screenWidth, int preferredWidth) {
        return Math.max(4, (screenWidth - preferredWidth) / 2);
    }
    public static int rowsPerPage(int screenHeight, int headerAndFooter, int rowHeight) {
        return Math.max(2, (screenHeight - headerAndFooter) / rowHeight);
    }
    public static boolean contains(int x, int y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
    public static int tabAt(int x, int y, int left, int top, int stride, int tabWidth, int count,
            int tabHeight) {
        if (y < top || y >= top + tabHeight || x < left || x >= left + stride * count) return -1;
        int index = (x - left) / stride;
        return (x - left) % stride < tabWidth ? index : -1;
    }
    public static int rowAt(int x, int y, int left, int top, int width, int height, int rows,
            IntPredicate available) {
        if (!contains(x, y, left, top, width, rows * height)) return -1;
        int row = (y - top) / height;
        return available.test(row) ? row : -1;
    }
    public static int pageAt(int x, int y, int width, int height, int page, int total, int pageSize) {
        if (!contains(x, y, 10, height - 15, width - 20, 15)) return 0;
        if (x < 38 && page > 0) return -1;
        if (x > width - 38 && total > (page + 1) * pageSize) return 1;
        return 0;
    }
    public static void panel(Canvas canvas, int x, int y, int width, int height, int border, int fill) {
        canvas.box(x, y, width, height, border);
        canvas.box(x + 1, y + 1, width - 2, height - 2, fill);
    }
    public static void tab(Canvas canvas, int x, int y, int width, int height,
            int border, int fill) {
        canvas.box(x, y, width, height, border);
        canvas.box(x + 1, y + 1, width - 2, height - 1, fill);
    }
    public static void row(Canvas canvas, int x, int y, int width, int height,
            int fill, boolean selected, int accent, int inset) {
        canvas.box(x, y, width, height, fill);
        if (selected) {
            canvas.box(x + inset, y, 2, height, accent);
            canvas.box(x + width - inset - 2, y, 2, height, accent);
        }
    }
    public static void sprite(Canvas canvas, String[] pixels, int x, int y,
            int ink, int shade, int highlight) {
        for (int row = 0; row < pixels.length; row++) {
            var line = pixels[row];
            for (int start = 0; start < line.length();) {
                char pixel = line.charAt(start);
                int end = start + 1;
                while (end < line.length() && line.charAt(end) == pixel) end++;
                if (pixel != '.') canvas.box(x + start, y + row, end - start, 1,
                        pixel == '*' ? highlight : pixel == '+' ? shade : ink);
                start = end;
            }
        }
    }
    private UiPrimitives() { }
}
