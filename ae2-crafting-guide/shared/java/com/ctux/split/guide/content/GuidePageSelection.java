package com.ctux.split.guide.content;

import com.ctux.ae2craftingtime.core.GuideChapterRegistry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

/** Selects and validates content before the renderer builds navigation or search. */
public final class GuidePageSelection {
    private static final String ROOT = "assets/ae2craftingtime/guides/ae2craftingtime/guide/";
    private static final Pattern LINK = Pattern.compile("!?(?:\\[[^]]*])\\(([^)#]+)(?:#[^)]*)?\\)");
    private static final Set<String> CORE_PAGES = Set.of(
            "index.md", "core-collection.md", "core-configure.md", "book-recipe.md");
    private static final Set<String> OPTIONAL_PAGES = Set.of("monitor.md");

    private GuidePageSelection() { }

    public static <K, V> Map<K, V> select(Map<K, V> loaded, boolean time,
            BiFunction<K, String, V> parse) {
        return select(loaded, time, false, parse);
    }

    public static <K, V> Map<K, V> select(Map<K, V> loaded, boolean time,
            boolean ukrainian, BiFunction<K, String, V> parse) {
        return select(loaded, GuideChapters.available(time),
                GuideChapterRegistry.contributions(), ukrainian, parse);
    }

    public static <K, V> Map<K, V> select(Map<K, V> loaded, Set<String> capabilities,
            List<GuideChapterRegistry.Chapter> contributions,
            BiFunction<K, String, V> parse) {
        return select(loaded, capabilities, contributions, false, parse);
    }

    public static <K, V> Map<K, V> select(Map<K, V> loaded, Set<String> capabilities,
            List<GuideChapterRegistry.Chapter> contributions, boolean ukrainian,
            BiFunction<K, String, V> parse) {
        var active = GuideChapters.resolve(capabilities, contributions);
        var availableEnglish = new HashSet<String>();
        var declaredEnglish = new HashSet<String>();
        var ukrainianByEnglish = new HashMap<String, String>();
        for (var chapter : contributions) declaredEnglish.add(chapter.englishPage());
        for (var chapter : active) {
            availableEnglish.add(chapter.englishPage());
            ukrainianByEnglish.put(chapter.englishPage(), chapter.ukrainianPage());
        }
        var loadedIds = new HashSet<String>();
        for (var id : loaded.keySet()) loadedIds.add(id.toString());
        for (var chapter : active) {
            if (!loadedIds.contains("ae2craftingtime:" + chapter.englishPage())) {
                report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_MISSING,
                        com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING);
                throw new IllegalStateException("Enabled chapter is not loaded: " + chapter.englishPage());
            }
            if (!resourceExists(chapter.ukrainianPage())) {
                report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_MISSING,
                        com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING);
                throw new IllegalStateException("Ukrainian chapter is missing: " + chapter.ukrainianPage());
            }
        }

        var selected = new LinkedHashMap<K, V>();
        var sourceByPath = new HashMap<String, String>();
        boolean time = capabilities.contains("ae2craftingtime");
        for (var entry : loaded.entrySet()) {
            String id = entry.getKey().toString();
            if (!id.startsWith("ae2craftingtime:")) {
                selected.put(entry.getKey(), entry.getValue());
                continue;
            }
            String path = id.substring(id.indexOf(':') + 1);
            if (path.startsWith("_uk_ua/")) continue;
            if ((OPTIONAL_PAGES.contains(path) && !availableEnglish.contains(path)) ||
                    !(time || CORE_PAGES.contains(path) || availableEnglish.contains(path)) ||
                    (declaredEnglish.contains(path) && !availableEnglish.contains(path)))
                continue;
            String source;
            if (path.equals("index.md")) {
                source = GuideChapters.index(capabilities, contributions, ukrainian);
                selected.put(entry.getKey(), parse.apply(entry.getKey(), source));
            } else {
                String sourcePath = ukrainian ?
                        ukrainianByEnglish.getOrDefault(path, "_uk_ua/" + path) : path;
                source = readResource(sourcePath);
                selected.put(entry.getKey(), ukrainian ? parse.apply(entry.getKey(), source) :
                        entry.getValue());
            }
            sourceByPath.put(path, source);
        }
        if (!sourceByPath.containsKey("index.md")) {
            report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_MISSING,
                    com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING);
            throw new IllegalStateException("Guide index missing after capability selection");
        }
        validateLinks(sourceByPath, ukrainian);
        report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_CHAPTER,
                com.ctux.ae2craftingtime.core.DebugEvent.Outcome.AVAILABLE);
        return Map.copyOf(selected);
    }

    private static void validateLinks(Map<String, String> sourceByPath, boolean ukrainian) {
        for (var entry : sourceByPath.entrySet()) {
            var matcher = LINK.matcher(entry.getValue());
            while (matcher.find()) {
                String link = matcher.group(1);
                if (link.contains("://") || link.startsWith("mailto:")) continue;
                Path parent = Path.of(entry.getKey()).getParent();
                String target = (parent == null ? Path.of(link) : parent.resolve(link))
                        .normalize().toString().replace('\\', '/');
                if (target.startsWith("..") || target.startsWith("/")) {
                    report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_NAVIGATION_FAILED,
                            com.ctux.ae2craftingtime.core.DebugEvent.Outcome.REJECTED);
                    throw new IllegalStateException("Guide link escapes content root: " + entry.getKey());
                }
                if (target.endsWith(".md")) {
                    if (!sourceByPath.containsKey(target)) {
                        report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_NAVIGATION_FAILED,
                                com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING);
                        throw new IllegalStateException("Guide link targets hidden or absent page: " +
                                entry.getKey() + " -> " + link);
                    }
                } else if (!resourceExists(ukrainian ? "_uk_ua/" + target : target) &&
                        !resourceExists(target)) {
                    report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_MISSING,
                            com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING);
                    throw new IllegalStateException("Guide asset missing: " + entry.getKey() + " -> " + link);
                }
            }
        }
    }

    private static boolean resourceExists(String path) {
        return GuidePageSelection.class.getClassLoader().getResource(ROOT + path) != null;
    }

    private static String readResource(String path) {
        try (var input = GuidePageSelection.class.getClassLoader().getResourceAsStream(ROOT + path)) {
            if (input == null) {
                report(com.ctux.ae2craftingtime.core.DebugEvent.Kind.GUIDE_MISSING,
                        com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING);
                throw new IllegalStateException("Guide page missing: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException error) {
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT, () ->
                    com.ctux.ae2craftingtime.core.DebugEvent.failure(
                            com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT,
                            com.ctux.ae2craftingtime.core.DebugEvent.Module.GUIDE, error));
            throw new IllegalStateException("Could not read Guide page: " + path, error);
        }
    }

    private static void report(com.ctux.ae2craftingtime.core.DebugEvent.Kind kind,
            com.ctux.ae2craftingtime.core.DebugEvent.Outcome outcome) {
        com.ctux.ae2craftingtime.core.DebugHub.emit(
                com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT, () ->
                com.ctux.ae2craftingtime.core.DebugEvent.of(
                        com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT,
                        com.ctux.ae2craftingtime.core.DebugEvent.Module.GUIDE,
                        kind, null, "ae2craftingguide:chapter", outcome));
    }
}
