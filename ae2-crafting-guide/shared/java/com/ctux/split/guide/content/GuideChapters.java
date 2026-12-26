package com.ctux.split.guide.content;

import com.ctux.ae2craftingtime.core.GuideChapterRegistry;
import com.ctux.ae2craftingtime.core.SplitCapabilities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Guide-owned rendering of Core's independent chapter contribution records. */
public final class GuideChapters {
    private static final List<GuideChapterRegistry.Chapter> BUILTIN = List.of(
            new GuideChapterRegistry.Chapter("core:collection", 0, "ae2craftingcore",
                    "core-collection.md", "_uk_ua/core-collection.md"),
            new GuideChapterRegistry.Chapter("core:configure", 1, "ae2craftingcore",
                    "core-configure.md", "_uk_ua/core-configure.md"),
            new GuideChapterRegistry.Chapter("core:recipe", 2, "ae2craftingcore",
                    "book-recipe.md", "_uk_ua/book-recipe.md"),
            new GuideChapterRegistry.Chapter("time:estimates", 10, "ae2craftingtime",
                    "getting-started.md", "_uk_ua/getting-started.md"),
            new GuideChapterRegistry.Chapter("time:features", 11, "ae2craftingtime",
                    "features/index.md", "_uk_ua/features/index.md"),
            new GuideChapterRegistry.Chapter("time:statuses", 12, "ae2craftingtime",
                    "statuses/index.md", "_uk_ua/statuses/index.md"));

    private GuideChapters() { }

    public static List<GuideChapterRegistry.Chapter> resolve(Set<String> available,
            List<GuideChapterRegistry.Chapter> contributions) {
        var all = new ArrayList<>(BUILTIN);
        all.addAll(contributions);
        var ids = new HashSet<String>();
        for (var chapter : all)
            if (!ids.add(chapter.id())) throw new IllegalArgumentException("Duplicate chapter: " + chapter.id());
        return all.stream().filter(chapter -> available.contains(chapter.capability()))
                .sorted(Comparator.comparingInt(GuideChapterRegistry.Chapter::order)
                        .thenComparing(GuideChapterRegistry.Chapter::id)).toList();
    }

    public static Set<String> available(boolean time) {
        var available = new HashSet<String>();
        available.add("ae2craftingcore");
        if (time) available.add("ae2craftingtime");
        if (SplitCapabilities.has("ae2issuesmonitor")) available.add("ae2issuesmonitor");
        if (SplitCapabilities.has("ae2craftingdebug")) available.add("ae2craftingdebug");
        return Set.copyOf(available);
    }

    public static String index(Set<String> available,
            List<GuideChapterRegistry.Chapter> contributions, boolean ukrainian) {
        var chapters = resolve(available, contributions);
        var text = new StringBuilder("---\nnavigation:\n  title: AE2 Crafting Time\n")
                .append("  icon: minecraft:book\n  position: 0\n---\n\n")
                .append(ukrainian ? "# Посібник AE2 Crafting Time\n\n" :
                        "# AE2 Crafting Time Guide\n\n");
        text.append(ukrainian ? "Цей посібник описує встановлені можливості.\n\n" :
                "This guide shows the capabilities installed in this instance.\n\n");
        for (var chapter : chapters) {
            var label = switch (chapter.id()) {
                case "core:collection" -> ukrainian ? "Збір даних" : "Collection";
                case "core:configure" -> ukrainian ? "Налаштування" : "Configure";
                case "core:recipe" -> ukrainian ? "Рецепт посібника" : "Guide recipe";
                case "time:estimates" -> ukrainian ? "Перший прогноз" : "Your first estimate";
                case "time:features" -> ukrainian ? "Можливості Time" : "Time features";
                case "time:statuses" -> ukrainian ? "Стани Time" : "Time statuses";
                case "monitor:issues" -> ukrainian ? "Монітор проблем" : "Issues Monitor";
                default -> chapter.id();
            };
            text.append("- [").append(label).append("](")
                    .append(chapter.englishPage())
                    .append(")\n");
        }
        return text.toString();
    }
}
