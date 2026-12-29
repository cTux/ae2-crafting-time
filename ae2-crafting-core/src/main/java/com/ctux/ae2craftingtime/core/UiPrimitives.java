package com.ctux.ae2craftingtime.core;

import java.util.function.IntPredicate;

/** Shared GUI-unit geometry and small canvas primitives for settings and monitor. */
public final class UiPrimitives {
    public static final int WINDOW_OVERLAY = 0x99070b11;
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
    /** Paint after the panel. Only the selected tab covers its top border. */
    public static void tab(Canvas canvas, int x, int y, int width, int heightAbovePanel,
            boolean selected, boolean hovered) {
        int border = selected ? 0xff63ddff : hovered ? 0xfff4faff : 0xff475668;
        int fill = selected ? 0xff123345 : hovered ? 0xff182735 : 0xff0b121a;
        tab(canvas, x, y, width, heightAbovePanel + (selected ? 1 : 0), border, fill);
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

    /** Both settings lists share a header, row height and fixed action area. */
    public record SettingsLayout(int frame, int top, int width, int footer, Scroll groups, Scroll rows) {
        public static SettingsLayout fit(int screenWidth, int screenHeight, int groupCount, int rowCount) {
            int width = Math.min(screenWidth - 8, 430);
            int frame = (screenWidth - width) / 2;
            int sidebar = Math.min(100, width / 4);
            int stride = 24;
            int capacity = Math.min(8, Math.max(1, (screenHeight - 78) / stride));
            int top = (screenHeight - capacity * stride - 74) / 2;
            int start = top + 28;
            int footer = start + capacity * stride + 17;
            var groups = new Scroll(frame + 8, start, sidebar, capacity, groupCount, stride);
            var rows = new Scroll(frame + sidebar + 16, start, width - sidebar - 24, capacity, rowCount, stride);
            return new SettingsLayout(frame, top, width, footer, groups, rows);
        }
    }

    /** Row-aligned viewport. Drawing, wheel and thumb dragging use identical bounds. */
    public record Scroll(int x, int y, int width, int capacity, int count, int stride) {
        public int endExclusive(int first) { return Math.min(count, clamp(first) + capacity); }
        public int rowY(int first, int index) { return y + (index - clamp(first)) * stride; }
        public int max() { return Math.max(0, count - capacity); }
        public int clamp(int offset) { return Math.max(0, Math.min(max(), offset)); }
        public int wheel(int offset, double delta) {
            return clamp(offset - (int) Math.copySign(Math.ceil(Math.abs(delta)), delta));
        }
        public int grab(int offset, int mouseY) {
            int distance = mouseY - top(offset);
            return distance < 0 || distance >= thumb() ? thumb() / 2 : distance;
        }
        public int height() { return capacity * stride - 4; }
        public int contentWidth() { return width - (max() > 0 ? 10 : 0); }
        public boolean over(int mx, int my) { return contains(mx, my, x, y, width, height()); }
        public boolean track(int mx, int my) {
            return max() > 0 && contains(mx, my, x + width - 7, y, 7, height());
        }
        public int thumb() { return Math.max(10, height() * capacity / Math.max(capacity, count)); }
        public int top(int offset) { return y + (height() - thumb()) * clamp(offset) / Math.max(1, max()); }
        public int drag(int top) {
            return clamp(Math.round((float) (top - y) * max() / Math.max(1, height() - thumb())));
        }
        public void draw(Canvas canvas, int offset) {
            if (max() == 0) return;
            canvas.box(x + width - 7, y, 7, height(), 0xff172330);
            canvas.box(x + width - 6, top(offset), 5, thumb(), 0xff63ddff);
        }
    }
    private UiPrimitives() { }
}
