package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import java.io.IOException;
import java.util.Map;
import java.util.function.Supplier;

/** Client-only injection point. Legacy Time has no split-Core class dependency. */
public final class TimeClientSettingsBridge {
    @FunctionalInterface public interface Saver { void save(Map<String, String> values) throws IOException; }
    private static Supplier<Map<String, String>> local;
    private static Supplier<CoreSettingsWire.Message> snapshot;
    private static Saver saver;
    private static java.util.function.Function<Object, Object> configure;
    public static void install(Supplier<Map<String, String>> values,
            Supplier<CoreSettingsWire.Message> server, Saver write,
            java.util.function.Function<Object, Object> screen) {
        local = values;
        snapshot = server;
        saver = write;
        configure = screen;
    }
    public static Map<String, String> local() {
        if (local == null) throw new IllegalStateException("split Time settings adapter missing");
        return local.get();
    }
    public static CoreSettingsWire.Message snapshot() { return snapshot == null ? null : snapshot.get(); }
    public static void save(Map<String, String> values) throws IOException {
        if (saver == null) throw new IllegalStateException("split Time settings adapter missing");
        saver.save(values);
    }
    public static Object configure(Object parent) {
        if (configure == null) throw new IllegalStateException("split Time settings adapter missing");
        return configure.apply(parent);
    }
    private TimeClientSettingsBridge() { }
}
