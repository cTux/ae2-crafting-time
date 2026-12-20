package com.ctux.ae2craftingtime.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Optional modules can register chapter references without linking Guide or its renderer. */
public final class GuideChapterRegistry {
    public record Chapter(String id, int order, String capability,
            String englishPage, String ukrainianPage) {
        public Chapter {
            Objects.requireNonNull(id);
            Objects.requireNonNull(capability);
            Objects.requireNonNull(englishPage);
            Objects.requireNonNull(ukrainianPage);
            if (!id.matches("[a-z0-9_-]+(:[a-z0-9_-]+)?"))
                throw new IllegalArgumentException("Invalid chapter ID: " + id);
            if (!capability.matches("[a-z0-9_]+"))
                throw new IllegalArgumentException("Invalid chapter capability: " + capability);
            if (!englishPage.matches("[a-z0-9_/-]+\\.md"))
                throw new IllegalArgumentException("Invalid English page: " + englishPage);
            if (!ukrainianPage.matches("_uk_ua/[a-z0-9_/-]+\\.md"))
                throw new IllegalArgumentException("Invalid Ukrainian page: " + ukrainianPage);
        }
    }

    private static final List<Chapter> CONTRIBUTIONS = new ArrayList<>();
    private static final List<String> BUILTIN_IDS = List.of("core:collection", "core:configure",
            "core:recipe", "time:estimates", "time:features", "time:statuses");

    private GuideChapterRegistry() { }

    public static synchronized void register(Chapter chapter) {
        Objects.requireNonNull(chapter);
        if (BUILTIN_IDS.contains(chapter.id()) ||
                CONTRIBUTIONS.stream().anyMatch(existing -> existing.id().equals(chapter.id())))
            throw new IllegalArgumentException("Duplicate chapter: " + chapter.id());
        CONTRIBUTIONS.add(chapter);
    }

    public static synchronized List<Chapter> contributions() {
        return List.copyOf(CONTRIBUTIONS);
    }
}
