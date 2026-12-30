package com.ctux.ae2craftingtime.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Field-wise owner import with recoverable source bytes and atomic replacement. */
public final class SplitSettingsStore {
    public record Loaded(Map<String, String> values, List<String> invalidKeys, boolean imported) {}

    public static synchronized Loaded load(
            Path destination,
            Path scopedLegacy,
            Path common,
            String owner,
            SplitSettingsRegistry.Scope scope,
            SplitSettingsRegistry registry)
            throws IOException {
        var entries = registry.visible(java.util.Set.of(owner), scope);
        if (entries.isEmpty()) return new Loaded(Map.of(), List.of(), false);
        if ((Files.exists(destination) && !Files.isRegularFile(destination))
                || (Files.exists(scopedLegacy) && !Files.isRegularFile(scopedLegacy))
                || (Files.exists(common) && !Files.isRegularFile(common)))
            throw new IOException("settings source or destination is not a regular file");
        var values = defaults(entries);
        var invalid = new ArrayList<String>();
        Path marker = destination.resolveSibling(destination.getFileName() + ".m5-migrated");
        boolean samePath = destination.equals(scopedLegacy);
        boolean imported = false;
        if (Files.isRegularFile(destination) && (!samePath || Files.isRegularFile(marker))) {
            read(destination, values, invalid, owner, scope, registry);
        } else {
            var sources = new ArrayList<Path>();
            if (Files.isRegularFile(common) && !common.equals(scopedLegacy)) sources.add(common);
            if (Files.isRegularFile(scopedLegacy)) sources.add(scopedLegacy);
            var provenance = new ArrayList<String>();
            for (var source : sources) {
                byte[] original = Files.readAllBytes(source);
                String sourceHash = sha256(original);
                read(source, values, invalid, owner, scope, registry);
                Path backup =
                        source.resolveSibling(
                                source.getFileName() + ".m5-original-" + sourceHash + ".bak");
                if (!Files.exists(backup)) atomicWrite(backup, original);
                if (!java.util.Arrays.equals(Files.readAllBytes(backup), original))
                    throw new IOException("settings recovery copy mismatch: " + backup);
                provenance.add(source + " sha256=" + sourceHash);
                imported = true;
            }
            save(destination, values, owner, scope, registry);
            atomicWrite(
                    marker,
                    (provenance.isEmpty() ? "defaults" : String.join("\n", provenance))
                            .getBytes(StandardCharsets.UTF_8));
        }
        return new Loaded(Map.copyOf(values), List.copyOf(invalid), imported);
    }

    public static void save(
            Path destination,
            Map<String, String> changed,
            String owner,
            SplitSettingsRegistry.Scope scope,
            SplitSettingsRegistry registry)
            throws IOException {
        saveAll(Map.of(owner, destination), changed, scope, registry);
    }

    /**
     * Prepare every owner before replacing any file; roll back completed replacements on failure.
     */
    public static synchronized void saveAll(
            Map<String, Path> destinations,
            Map<String, String> changed,
            SplitSettingsRegistry.Scope scope,
            SplitSettingsRegistry registry)
            throws IOException {
        saveAll(destinations, changed, scope, registry, SplitSettingsStore::atomicWrite);
    }

    @FunctionalInterface
    interface Writer {
        void write(Path path, byte[] bytes) throws IOException;
    }

    static synchronized void saveAll(
            Map<String, Path> destinations,
            Map<String, String> changed,
            SplitSettingsRegistry.Scope scope,
            SplitSettingsRegistry registry,
            Writer writer)
            throws IOException {
        var prepared = new LinkedHashMap<Path, byte[]>();
        var originals = new LinkedHashMap<Path, byte[]>();
        for (var destination : destinations.entrySet()) {
            if (registry.visible(java.util.Set.of(destination.getKey()), scope).isEmpty()) continue;
            var path = destination.getValue();
            if (Files.exists(path) && !Files.isRegularFile(path))
                throw new IOException("settings destination is not a regular file: " + path);
            originals.put(path, Files.exists(path) ? Files.readAllBytes(path) : null);
            prepared.put(path, render(path, changed, destination.getKey(), scope, registry));
        }
        // Recovery copies also preserve malformed known values that a successful Save replaces.
        for (var original : originals.entrySet())
            if (original.getValue() != null) preserve(original.getKey(), original.getValue());
        var committed = new ArrayList<Path>();
        try {
            for (var next : prepared.entrySet()) {
                writer.write(next.getKey(), next.getValue());
                committed.add(next.getKey());
            }
        } catch (IOException failure) {
            for (int index = committed.size() - 1; index >= 0; index--) {
                var path = committed.get(index);
                try {
                    if (originals.get(path) == null) Files.deleteIfExists(path);
                    else writer.write(path, originals.get(path));
                } catch (IOException rollback) {
                    failure.addSuppressed(rollback);
                }
            }
            throw failure;
        }
    }

    private static byte[] render(
            Path destination,
            Map<String, String> changed,
            String owner,
            SplitSettingsRegistry.Scope scope,
            SplitSettingsRegistry registry)
            throws IOException {
        var all =
                Files.isRegularFile(destination)
                        ? Files.readAllLines(destination)
                        : List.<String>of();
        var untouched = new ArrayList<String>();
        for (var line : all) {
            var parts = line.split("=", 2);
            if (parts.length == 2) {
                var key = parts[0].trim();
                var id = owner + ":" + key;
                try {
                    registry.require(id, scope);
                    continue;
                } catch (IllegalArgumentException ignored) {
                }
            }
            untouched.add(line);
        }
        var lines = new ArrayList<>(untouched);
        if (lines.isEmpty())
            lines.add("# " + owner + " " + scope.name().toLowerCase() + " settings");
        for (var entry : registry.visible(java.util.Set.of(owner), scope)) {
            var value = entry.validate(changed.getOrDefault(entry.id(), entry.defaultValue()));
            lines.add(
                    entry.key()
                            + " = "
                            + (entry.kind() == SplitSettingsRegistry.Kind.COLOR
                                    ? "\"" + value + "\""
                                    : value));
        }
        return String.join(System.lineSeparator(), lines)
                .concat(System.lineSeparator())
                .getBytes(StandardCharsets.UTF_8);
    }

    private static LinkedHashMap<String, String> defaults(
            List<SplitSettingsRegistry.Entry> entries) {
        var values = new LinkedHashMap<String, String>();
        for (var entry : entries) values.put(entry.id(), entry.defaultValue());
        return values;
    }

    private static void read(
            Path path,
            Map<String, String> values,
            List<String> invalid,
            String owner,
            SplitSettingsRegistry.Scope scope,
            SplitSettingsRegistry registry)
            throws IOException {
        for (var line : Files.readAllLines(path)) {
            var parts = line.split("=", 2);
            if (parts.length != 2) continue;
            var id = owner + ":" + parts[0].trim();
            SplitSettingsRegistry.Entry entry;
            try {
                entry = registry.require(id, scope);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            String value = parts[1].trim();
            if (entry.kind() == SplitSettingsRegistry.Kind.COLOR
                    && value.length() >= 2
                    && value.startsWith("\"")
                    && value.endsWith("\"")) value = value.substring(1, value.length() - 1);
            try {
                values.put(id, entry.validate(value));
            } catch (IllegalArgumentException error) {
                invalid.add(id);
            }
        }
    }

    private static void preserve(Path source, byte[] original) throws IOException {
        var backup =
                source.resolveSibling(
                        source.getFileName() + ".m5-original-" + sha256(original) + ".bak");
        if (!Files.exists(backup)) atomicWrite(backup, original);
        if (!java.util.Arrays.equals(Files.readAllBytes(backup), original))
            throw new IOException("settings recovery copy mismatch: " + backup);
    }

    private static void atomicWrite(Path path, byte[] bytes) throws IOException {
        AtomicSettingsFile.replace(path, temporary -> Files.write(temporary, bytes));
    }

    private static String sha256(byte[] bytes) {
        return sha256(bytes, "SHA-256");
    }

    static String sha256(byte[] bytes, String algorithm) {
        try {
            var digest = MessageDigest.getInstance(algorithm).digest(bytes);
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private SplitSettingsStore() {}
}
