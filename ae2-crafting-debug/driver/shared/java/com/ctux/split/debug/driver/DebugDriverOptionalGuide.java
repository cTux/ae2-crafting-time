package com.ctux.split.debug.driver;

import com.ctux.split.guide.content.GuidePageSelection;
import com.ctux.split.guide.content.GuideChapters;
import com.ctux.ae2craftingtime.core.GuideChapterRegistry;

/** Projects a missing loaded chapter through Guide's real selection boundary. */
final class DebugDriverOptionalGuide {
    static boolean availableChapters(boolean time, boolean monitor) {
        var capabilities = GuideChapters.available(time);
        if (capabilities.contains("ae2issuesmonitor") != monitor)
            throw new IllegalStateException("Guide capability graph differs from native case");
        var contributions = GuideChapterRegistry.contributions();
        var loaded = new java.util.LinkedHashMap<String, String>();
        for (var path : java.util.List.of("index.md", "core-collection.md", "core-configure.md",
                "book-recipe.md")) loaded.put("ae2craftingtime:" + path, path);
        if (time) {
            loaded.put("ae2craftingtime:getting-started.md", "loaded");
            for (var path : java.util.List.of("index", "addon-support", "confidence",
                    "configuration", "crafting-suspension", "crafting-tree", "delay-diagnostics",
                    "details-and-reset", "guide-book", "job-accuracy", "learning-throughput",
                    "me-requester", "saved-history", "sorting-and-colors", "time-estimates"))
                loaded.put("ae2craftingtime:features/" + path + ".md", "loaded");
            for (var path : java.util.List.of("index", "chance-output", "delayed", "estimated",
                    "input-blocked", "locked", "no-channel", "no-data-yet", "no-power",
                    "no-provider", "no-space", "no-target", "recurrent", "waiting"))
                loaded.put("ae2craftingtime:statuses/" + path + ".md", "loaded");
        }
        for (var chapter : GuideChapters.resolve(capabilities, contributions))
            loaded.put("ae2craftingtime:" + chapter.englishPage(), chapter.englishPage());
        var selected = GuidePageSelection.select(loaded, capabilities, contributions,
                false, (id, source) -> source);
        var index = selected.get("ae2craftingtime:index.md");
        if (index == null || !index.contains("core-collection.md") ||
                index.contains("getting-started.md") != time ||
                index.contains("monitor.md") != monitor)
            throw new IllegalStateException("Guide index does not match installed chapters");
        return true;
    }

    static boolean missingLoadedChapter() {
        try {
            GuidePageSelection.select(java.util.Map.of("ae2craftingtime:index.md", "index"),
                    java.util.Set.of("ae2craftingcore"), java.util.List.of(), false,
                    (id, source) -> source);
            return false;
        } catch (IllegalStateException expected) {
            return expected.getMessage().startsWith("Enabled chapter is not loaded:");
        }
    }
    private DebugDriverOptionalGuide() { }
}
