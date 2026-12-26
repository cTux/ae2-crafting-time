package com.ctux.split.time.client;

import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.mc1201.TimeClientSettingsBridge;
import com.ctux.split.core.client.CoreClientSettings;

/** Physical-client owner registration for the shared Core Configure screen. */
public final class TimeCoreSettingsAdapter {
    public static void install() {
        CoreClientSettings.activateOwner(SplitSettingsRegistry.TIME);
        TimeClientSettingsBridge.install(CoreClientSettings::local, CoreClientSettings::snapshot,
                CoreClientSettings::saveLocal,
                parent -> CoreClientSettings.configure((net.minecraft.client.gui.screens.Screen) parent));
    }
    private TimeCoreSettingsAdapter() { }
}
