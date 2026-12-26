package com.ctux.split.core.driver;

import net.minecraft.client.Minecraft;

/** Loaded only by the optional Mod Menu case. */
final class CoreSettingsDriverModMenu {
    static net.minecraft.client.gui.screens.Screen open(Minecraft client) {
        var entry = net.fabricmc.loader.api.FabricLoader.getInstance().getEntrypoints("modmenu",
                com.terraformersmc.modmenu.api.ModMenuApi.class).stream()
                .filter(api -> api.getClass().getName().equals("com.ctux.split.core.client.CoreModMenu"))
                .findFirst().orElseThrow(() -> new IllegalStateException("Core Mod Menu entrypoint absent"));
        return entry.getModConfigScreenFactory().create(client.screen);
    }
    private CoreSettingsDriverModMenu() { }
}
