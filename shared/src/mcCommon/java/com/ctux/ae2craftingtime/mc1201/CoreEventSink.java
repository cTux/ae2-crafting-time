package com.ctux.ae2craftingtime.mc1201;

import java.util.function.BiConsumer;

/** Optional legacy integration diagnostics, never required by Core. */
public final class CoreEventSink {
    private static BiConsumer<String, String> cpu = (id, event) -> { };
    private static java.util.function.Consumer<String> normalized = id -> { };

    public static void install(BiConsumer<String, String> sink) { cpu = sink; }
    public static void installNormalized(java.util.function.Consumer<String> sink) { normalized = sink; }
    public static void reset() {
        cpu = (id, event) -> { };
        normalized = id -> { };
    }
    public static void cpu(String id, String event) { cpu.accept(id, event); }
    public static void normalized(String id) { normalized.accept(id); }

    private CoreEventSink() { }
}
