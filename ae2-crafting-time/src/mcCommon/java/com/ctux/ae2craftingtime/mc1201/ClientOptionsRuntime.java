package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.ClientConfig;
import com.ctux.ae2craftingtime.core.ClientConfigFile;
import com.ctux.ae2craftingtime.core.ClientServerConfigCache;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.TtcColor;
import com.ctux.ae2craftingtime.mc1201.net.WarningPreferenceC2S;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Client-only loaded state; the screen edits a copy and applies it after a successful save. */
public final class ClientOptionsRuntime {
    private static ClientConfig current = new ClientConfig();
    private static Path path;
    private static boolean splitTime;
    private static java.util.Map<String, String> splitValues;
    private static final ClientServerConfigCache SERVER_SETTINGS = new ClientServerConfigCache();
    private static Object splitSnapshot;
    private static java.util.Map<String, String> synchronizedValues;
    private static BooleanSupplier connectionSupport = () -> StatsNetwork.canSend();

    static void setConnectionSupportForTests(BooleanSupplier support) {
        connectionSupport = support == null ? () -> StatsNetwork.canSend() : support;
    }

    public static void initialize(Path configDirectory) {
        path = configDirectory.resolve("ae2craftingtime-client.toml");
        splitTime = ServerOptionsRuntime.coreOwnership();
        if (splitTime) {
            refreshSplit();
            return;
        }
        try {
            current =
                    ClientConfigFile.load(
                            path, configDirectory.resolve("ae2craftingtime-common.toml"));
        } catch (IOException error) {
            LoggerFactory.getLogger("ae2craftingtime")
                    .warn("Could not read client options; using defaults", error);
            current = new ClientConfig();
        }
        TtcBadge.BACKGROUND = badgeBackground();
    }

    private static void refreshSplit() {
        if (!splitTime) return;
        var latest = TimeClientSettingsBridge.local();
        if (latest == splitValues) return;
        var previous = current;
        current = com.ctux.ae2craftingtime.core.TimeClientSettings.read(latest);
        splitValues = latest;
        TtcBadge.BACKGROUND = badgeBackground();
        if (Minecraft.getInstance().gui != null
                && (previous.features().enabled(OptionFeature.SHOW_EMOJI)
                                != current.features().enabled(OptionFeature.SHOW_EMOJI)
                        || previous.features().enabled(OptionFeature.INSTANT_STATUS)
                                != current.features().enabled(OptionFeature.INSTANT_STATUS)))
            Minecraft.getInstance().gui.getChat().rescaleChat();
    }

    public static ClientConfig current() {
        refreshSplit();
        return current;
    }

    public static net.minecraft.client.gui.screens.Screen configure(
            net.minecraft.client.gui.screens.Screen parent) {
        return splitTime
                ? (net.minecraft.client.gui.screens.Screen)
                        TimeClientSettingsBridge.configure(parent)
                : new OptionsScreen(parent);
    }

    static void clearSession() {
        SERVER_SETTINGS.clear();
        splitSnapshot = null;
        synchronizedValues = null;
    }

    /** Send the private warning preference after Core's authenticated snapshot arrives. */
    public static void tick() {
        if (!splitTime) return;
        refreshSplit();
        var snapshot = TimeClientSettingsBridge.snapshot();
        if (snapshot == null || !connectionSupport.getAsBoolean()) {
            clearSession();
            return;
        }
        SERVER_SETTINGS.read(snapshot);
        if (snapshot != splitSnapshot || splitValues != synchronizedValues) {
            syncWarningPreference();
            splitSnapshot = snapshot;
            synchronizedValues = splitValues;
        }
    }

    public static boolean textShadow() {
        return current().features().enabled(OptionFeature.TEXT_SHADOW);
    }

    public static boolean profilingEnabled() {
        if (!connectionSupport.getAsBoolean()) return false;
        var config = serverConfig();
        return config == null || config.features().enabled(OptionFeature.PROFILING);
    }

    public static boolean enabled(OptionFeature feature) {
        if (!connectionSupport.getAsBoolean() || !current().features().enabled(feature))
            return false;
        // Compact quantities use AE2's own row amounts, even when the server stops profiling.
        if (feature == OptionFeature.COMPACT_STATUS_AMOUNTS) return true;
        var config = serverConfig();
        if (config != null
                && feature != OptionFeature.RECEIVE_CRAFT_WARNINGS
                && !profilingEnabled()) return false;
        var serverFeature =
                switch (feature) {
                    case ACCURACY_DETAILS -> OptionFeature.ACCURACY_RECORDING;
                    case WAITING_STATUS -> OptionFeature.WAITING_TRACKING;
                    case DELAYED_STATUS -> OptionFeature.DELAYED_DETECTION;
                    case CHANCE_OUTPUT_STATUS -> OptionFeature.CHANCE_OUTPUT_DETECTION;
                    case RECURRENT_STATUS -> OptionFeature.RECURRENT_DETECTION;
                    case NO_PROVIDER_STATUS -> OptionFeature.NO_PROVIDER_DETECTION;
                    case NO_POWER_STATUS -> OptionFeature.NO_POWER_DETECTION;
                    case NO_SPACE_STATUS -> OptionFeature.NO_SPACE_DETECTION;
                    case NO_CHANNEL_STATUS -> OptionFeature.NO_CHANNEL_DETECTION;
                    case NO_TARGET_STATUS -> OptionFeature.NO_TARGET_DETECTION;
                    case INPUT_BLOCKED_STATUS -> OptionFeature.INPUT_BLOCKED_DETECTION;
                    default -> null;
                };
        return serverFeature == null || config == null || config.features().enabled(serverFeature);
    }

    private static com.ctux.ae2craftingtime.core.ServerConfig serverConfig() {
        if (!splitTime) {
            var snapshot = ClientServerOptions.snapshot();
            return snapshot == null ? null : snapshot.config();
        }
        return SERVER_SETTINGS.read(TimeClientSettingsBridge.snapshot());
    }

    public static int ttcColor(double seconds, double min, double max) {
        if (!enabled(OptionFeature.TTC_COLORS)) return current().color(ClientConfig.Color.TOTAL);
        return TtcColor.forMilliseconds(
                seconds,
                min,
                max,
                current.color(ClientConfig.Color.FAST),
                current.color(ClientConfig.Color.MIDDLE),
                current.color(ClientConfig.Color.SLOW));
    }

    public static int badgeBackground() {
        return current().badgeOpacity() << 24 | current.color(ClientConfig.Color.BADGE);
    }

    public static void apply(ClientConfig changed) throws IOException {
        var before = current();
        var emojiChanged =
                before.features().enabled(OptionFeature.SHOW_EMOJI)
                                != changed.features().enabled(OptionFeature.SHOW_EMOJI)
                        || before.features().enabled(OptionFeature.INSTANT_STATUS)
                                != changed.features().enabled(OptionFeature.INSTANT_STATUS);
        if (splitTime) {
            var merged = new java.util.LinkedHashMap<>(TimeClientSettingsBridge.local());
            merged.putAll(com.ctux.ae2craftingtime.core.TimeClientSettings.write(changed));
            TimeClientSettingsBridge.save(merged);
            splitValues = TimeClientSettingsBridge.local();
        } else ClientConfigFile.save(path, changed);
        current = changed.copy();
        TtcBadge.BACKGROUND = badgeBackground();
        if (emojiChanged) Minecraft.getInstance().gui.getChat().rescaleChat();
        syncWarningPreference();
    }

    public static void syncWarningPreference() {
        if (Minecraft.getInstance().getConnection() != null) {
            StatsNetwork.sendToServer(
                    new WarningPreferenceC2S(
                            current().features().enabled(OptionFeature.RECEIVE_CRAFT_WARNINGS)));
        }
    }

    private ClientOptionsRuntime() {}
}
