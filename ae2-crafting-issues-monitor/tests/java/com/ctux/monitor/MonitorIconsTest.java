package com.ctux.monitor;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

class MonitorIconsTest {
    private record Pixel(int x, int y) {}

    private static class Raster implements MonitorView.Canvas {
        final Set<Pixel> visible = new HashSet<>();

        @Override public void box(int x, int y, int width, int height, int color) {
            if ((color >>> 24) == 0) return;
            for (int row = y; row < y + height; row++)
                for (int col = x; col < x + width; col++) visible.add(new Pixel(col, row));
        }

        @Override public void text(String value, int x, int y, int color, int max) {
            fail("Monitor icons must be independent of the resource pack font");
        }

        @Override public void icon(ItemStack item, int x, int y) {
            fail("Monitor symbols must not depend on an item texture");
        }
    }

    @Test void filtersHaveDistinctSilhouettesInsideTheirTabs() {
        var shapes = new HashSet<Set<Pixel>>();
        for (int i = 0; i < 3; i++) {
            var canvas = new Raster();
            MonitorIcons.tab(canvas, i, 11, 20);
            assertFalse(canvas.visible.isEmpty());
            assertTrue(canvas.visible.stream().allMatch(p -> p.x >= 11 && p.x < 24 && p.y >= 20 && p.y < 33));
            assertTrue(shapes.add(canvas.visible), "Filter " + i + " repeats a silhouette");
        }
    }

    @Test void locationCrosshairAndInformationMarkerStayDistinctWithoutColor() {
        var located = new Raster();
        var unavailable = new Raster();
        MonitorIcons.marker(located, 16, 9, true);
        MonitorIcons.marker(unavailable, 16, 9, false);
        for (int delta = -2; delta <= 2; delta++) {
            assertTrue(located.visible.contains(new Pixel(16 + delta, 9)));
            assertTrue(located.visible.contains(new Pixel(16, 9 + delta)));
        }
        assertFalse(unavailable.visible.contains(new Pixel(14, 9)));
        assertTrue(unavailable.visible.contains(new Pixel(16, 6)));
        assertFalse(unavailable.visible.contains(new Pixel(16, 7)));
        assertTrue(unavailable.visible.contains(new Pixel(16, 12)));
    }
}
