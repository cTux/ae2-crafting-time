package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GuideChapterRegistryTest {
    @Test
    void validatesIndependentMetadataAndRegistration() throws Exception {
        var constructor = GuideChapterRegistry.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertNotNull(constructor.newInstance());
        var first = new GuideChapterRegistry.Chapter("dev:first", 10, "ae2issuesmonitor",
                "dev-first.md", "_uk_ua/dev-first.md");
        var second = new GuideChapterRegistry.Chapter("dev:second", 11, "ae2craftingdebug",
                "dev-second.md", "_uk_ua/dev-second.md");
        GuideChapterRegistry.register(first);
        GuideChapterRegistry.register(second);
        assertEquals(first, GuideChapterRegistry.contributions().get(0));
        assertEquals(second, GuideChapterRegistry.contributions().get(1));
        assertThrows(UnsupportedOperationException.class,
                () -> GuideChapterRegistry.contributions().clear());
        assertThrows(IllegalArgumentException.class, () -> GuideChapterRegistry.register(first));
        assertThrows(IllegalArgumentException.class, () -> GuideChapterRegistry.register(
                new GuideChapterRegistry.Chapter("core:collection", 0, "ae2craftingcore",
                        "core-collection.md", "_uk_ua/core-collection.md")));
        assertThrows(NullPointerException.class, () -> GuideChapterRegistry.register(null));
        assertThrows(NullPointerException.class, () -> new GuideChapterRegistry.Chapter(
                null, 0, "ae2craftingcore", "a.md", "_uk_ua/a.md"));
        assertThrows(NullPointerException.class, () -> new GuideChapterRegistry.Chapter(
                "x", 0, null, "a.md", "_uk_ua/a.md"));
        assertThrows(NullPointerException.class, () -> new GuideChapterRegistry.Chapter(
                "x", 0, "ae2craftingcore", null, "_uk_ua/a.md"));
        assertThrows(NullPointerException.class, () -> new GuideChapterRegistry.Chapter(
                "x", 0, "ae2craftingcore", "a.md", null));
        assertThrows(IllegalArgumentException.class, () -> new GuideChapterRegistry.Chapter(
                "bad/path", 0, "ae2craftingcore", "a.md", "_uk_ua/a.md"));
        assertThrows(IllegalArgumentException.class, () -> new GuideChapterRegistry.Chapter(
                "x", 0, "bad-capability", "a.md", "_uk_ua/a.md"));
        assertThrows(IllegalArgumentException.class, () -> new GuideChapterRegistry.Chapter(
                "x", 0, "ae2craftingcore", "../outside.md", "_uk_ua/a.md"));
        assertThrows(IllegalArgumentException.class, () -> new GuideChapterRegistry.Chapter(
                "x", 0, "ae2craftingcore", "a.md", "_uk_ua/../outside.md"));
    }
}
