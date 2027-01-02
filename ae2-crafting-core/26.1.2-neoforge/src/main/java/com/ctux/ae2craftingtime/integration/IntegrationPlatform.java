package com.ctux.ae2craftingtime.integration;

import net.neoforged.fml.loading.FMLLoader;

/** Early loader metadata only; never accesses the late runtime ModList. */
public final class IntegrationPlatform {
    private IntegrationPlatform() {}

    public static final String TARGET = "26.1.2-neoforge";

    public static boolean isClient() {
        return FMLLoader.getCurrent().getDist().isClient();
    }

    public static String version(String modId) {
        return FMLLoader.getCurrent().getLoadingModList().getMods().stream()
                .filter(mod -> mod.getModId().equals(modId))
                .map(mod -> mod.getVersion().toString())
                .findFirst()
                .orElse(null);
    }
}
