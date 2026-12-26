package com.ctux.monitor;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LegacyMonitorIconsTest {
    @Test void filtersHaveDistinctSilhouettesInsideTheirTabs() {
        var shapes = new HashSet<Set<MonitorIconsTest.Pixel>>();
        for (int i = 0; i < 3; i++) {
            var canvas = new MonitorIconsTest.Raster();
            MonitorIcons.tab(canvas, i, 11, 20);
            assertFalse(canvas.visible.isEmpty());
            assertTrue(canvas.visible.stream().allMatch(p -> p.x() >= 11 && p.x() < 24 && p.y() >= 20 && p.y() < 33));
            assertTrue(shapes.add(canvas.visible), "Filter " + i + " repeats a silhouette");
        }
    }
}
