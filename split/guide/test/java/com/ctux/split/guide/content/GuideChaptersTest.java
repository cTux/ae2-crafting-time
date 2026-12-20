package com.ctux.split.guide.content;

import static org.junit.jupiter.api.Assertions.*;

import com.ctux.ae2craftingtime.core.GuideChapterRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GuideChaptersTest {
    @Test
    void monitorContributionHasReadableLabelsInBothLocales() {
        var monitor = new GuideChapterRegistry.Chapter("monitor:issues", 40,
                "ae2issuesmonitor", "monitor.md", "_uk_ua/monitor.md");
        var available = Set.of("ae2craftingcore", "ae2issuesmonitor");
        assertTrue(GuideChapters.index(available, List.of(monitor), false)
                .contains("[Issues Monitor](monitor.md)"));
        assertTrue(GuideChapters.index(available, List.of(monitor), true)
                .contains("[Монітор проблем](monitor.md)"));
    }

    private static LinkedHashMap<String, String> pages() {
        var pages = new LinkedHashMap<String, String>();
        try {
            var root = Path.of(GuideChaptersTest.class.getClassLoader().getResource(
                    "assets/ae2craftingtime/guides/ae2craftingtime/guide/index.md").toURI())
                    .getParent();
            try (var files = Files.walk(root)) {
                files.filter(path -> path.toString().endsWith(".md"))
                        .map(root::relativize)
                        .map(path -> path.toString().replace('\\', '/'))
                        .forEach(path -> pages.put("ae2craftingtime:" + path, "loaded"));
            }
        } catch (Exception error) {
            throw new IllegalStateException("Could not enumerate test guide pages", error);
        }
        for (var path : List.of("index.md", "core-collection.md", "core-configure.md",
                "book-recipe.md", "getting-started.md", "features/index.md", "statuses/index.md"))
            pages.put("ae2craftingtime:" + path, "loaded");
        for (var path : List.of("dev-monitor.md", "dev-debug.md", "monitor.md"))
            pages.put("ae2craftingtime:" + path, "loaded");
        pages.put("ae2:unrelated.md", "AE2");
        pages.put("ae2:index.md", "AE2 index");
        pages.put("ae2:_uk_ua/index.md", "AE2 translated index");
        return pages;
    }

    @Test
    void coreOnlyRemovesTimePagesWithoutTouchingAe2() {
        var core = GuidePageSelection.select(pages(), Set.of("ae2craftingcore"), List.of(),
                (id, markdown) -> markdown);
        assertTrue(core.containsKey("ae2:unrelated.md"));
        assertEquals("AE2 index", core.get("ae2:index.md"));
        assertEquals("AE2 translated index", core.get("ae2:_uk_ua/index.md"));
        assertTrue(core.containsKey("ae2craftingtime:core-collection.md"));
        assertFalse(core.containsKey("ae2craftingtime:getting-started.md"));
        assertFalse(core.get("ae2craftingtime:index.md").contains("getting-started.md"));
        var withTime = GuideChapters.resolve(Set.of("ae2craftingcore", "ae2craftingtime"), List.of());
        assertTrue(withTime.stream().anyMatch(chapter -> chapter.id().equals("time:statuses")));
        assertTrue(GuideChapters.index(Set.of("ae2craftingcore", "ae2craftingtime"),
                List.of(), false).contains("getting-started.md"));
        var timeOnly = GuidePageSelection.select(pages(),
                Set.of("ae2craftingcore", "ae2craftingtime"), List.of(),
                (id, markdown) -> markdown);
        assertFalse(timeOnly.containsKey("ae2craftingtime:monitor.md"));
        var monitor = new GuideChapterRegistry.Chapter("monitor:issues", 40,
                "ae2issuesmonitor", "monitor.md", "_uk_ua/monitor.md");
        var withMonitor = GuidePageSelection.select(pages(),
                Set.of("ae2craftingcore", "ae2craftingtime", "ae2issuesmonitor"),
                List.of(monitor), (id, markdown) -> markdown);
        assertTrue(withMonitor.containsKey("ae2craftingtime:monitor.md"));
        assertTrue(withMonitor.get("ae2craftingtime:index.md").contains("monitor.md"));
    }

    @Test
    void independentlyRegisteredChaptersNeedCapabilityAndTheirRealLocalizedResource() {
        var monitor = new GuideChapterRegistry.Chapter("dev:monitor", 50, "ae2issuesmonitor",
                "dev-monitor.md", "_uk_ua/monitor-translated.md");
        var debug = new GuideChapterRegistry.Chapter("dev:debug", 51, "ae2craftingdebug",
                "dev-debug.md", "_uk_ua/dev-debug.md");
        var selected = GuidePageSelection.select(pages(),
                Set.of("ae2craftingcore", "ae2issuesmonitor"), List.of(monitor, debug),
                true, (id, markdown) -> markdown);
        assertTrue(selected.get("ae2craftingtime:dev-monitor.md").contains("Українська сторінка"));
        assertFalse(selected.containsKey("ae2craftingtime:dev-debug.md"));
        assertEquals("AE2 index", selected.get("ae2:index.md"));
        assertEquals("AE2 translated index", selected.get("ae2:_uk_ua/index.md"));
        assertTrue(selected.get("ae2craftingtime:index.md").contains("dev-monitor.md"));
        assertFalse(selected.get("ae2craftingtime:index.md").contains("monitor-translated.md"));
        assertFalse(selected.get("ae2craftingtime:index.md").contains("dev-debug.md"));
        assertThrows(IllegalStateException.class, () -> GuidePageSelection.select(pages(),
                Set.of("ae2craftingcore", "ae2issuesmonitor"), List.of(
                        new GuideChapterRegistry.Chapter("dev:missing", 60, "ae2issuesmonitor",
                                "missing.md", "_uk_ua/missing.md")),
                true, (id, markdown) -> markdown));
        assertThrows(IllegalStateException.class, () -> GuidePageSelection.select(pages(),
                Set.of("ae2craftingcore", "ae2issuesmonitor"), List.of(
                        new GuideChapterRegistry.Chapter("dev:wrong-translation", 60, "ae2issuesmonitor",
                                "dev-monitor.md", "_uk_ua/missing.md")),
                true, (id, markdown) -> markdown));
        assertThrows(IllegalStateException.class, () -> GuidePageSelection.select(pages(),
                Set.of("ae2craftingcore", "ae2issuesmonitor"), List.of(
                        new GuideChapterRegistry.Chapter("dev:broken-localized-link", 60,
                                "ae2issuesmonitor", "dev-monitor.md", "_uk_ua/bad-translation.md")),
                true, (id, markdown) -> markdown));
    }

    @Test
    void rejectsLinksToHiddenPagesBeforeIndexing() {
        var input = pages();
        input.put("ae2craftingtime:bad.md", "loaded");
        var chapter = new GuideChapterRegistry.Chapter("dev:bad", 60, "ae2issuesmonitor",
                "bad.md", "_uk_ua/bad.md");
        assertThrows(IllegalStateException.class, () -> GuidePageSelection.select(input,
                Set.of("ae2craftingcore", "ae2issuesmonitor"), List.of(chapter),
                (id, markdown) -> markdown));
    }
}
