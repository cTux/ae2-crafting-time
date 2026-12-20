package com.ctux.split.debug.driver;

import com.ctux.split.guide.content.GuidePageSelection;

/** Projects a missing loaded chapter through Guide's real selection boundary. */
final class DebugDriverOptionalGuide {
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
