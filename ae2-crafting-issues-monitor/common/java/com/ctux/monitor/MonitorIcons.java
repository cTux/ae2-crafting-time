package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.UiPrimitives;

/** Pixel art in GUI units, independent of the current resource pack's font. */
final class MonitorIcons {
    private static final String[][] TABS = {
        {
            ".###########.",
            ".+++++++++++.",
            "..#.......#..",
            "..#.*+++*.#..",
            "...#.*+*.#...",
            "....#.*.#....",
            ".....+*+.....",
            "....#.*.#....",
            "...#..+..#...",
            "..#..+*+..#..",
            "..#.*+++*.#..",
            ".###########.",
            ".+++++++++++."
        }, {
            "......*......",
            ".....*#*.....",
            ".....###.....",
            "....##+##....",
            "....##.##....",
            "...###.###...",
            "...##+.+##...",
            "..###...###..",
            "..#########..",
            ".#####.#####.",
            ".###########.",
            "#############",
            "+++++++++++++"
        }, {
            "....#####....",
            "..##+++++##..",
            ".#+.......+#.",
            ".#.......*.#.",
            "#+......*#.+#",
            "#......*#...#",
            "#..*..*#....#",
            "#..##*#.....#",
            "#+..##.....+#",
            ".#.........#.",
            ".#+.......+#.",
            "..##+++++##..",
            "....#####...."
        }
    };
    private static final int[] INK = {0xff63ddff, 0xffffbf50, 0xff66edaa};
    private static final int[] SHADE = {0xff238cae, 0xffc57429, 0xff26936c};

    static void tab(MonitorView.Canvas c, int index, int x, int y) {
        UiPrimitives.sprite(c, TABS[index], x, y, INK[index], SHADE[index], 0xfff5ffff);
    }

    static void marker(MonitorView.Canvas c, int x, int y, boolean located) {
        if (located) {
            c.box(x - 2, y, 5, 1, INK[0]);
            c.box(x, y - 2, 1, 5, INK[0]);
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
