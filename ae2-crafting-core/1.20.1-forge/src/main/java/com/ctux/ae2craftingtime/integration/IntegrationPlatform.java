package com.ctux.ae2craftingtime.integration;

import net.minecraftforge.fml.loading.FMLLoader;

/** Early loader metadata only; never accesses the late runtime ModList. */
public final class IntegrationPlatform {
    private IntegrationPlatform() {}

    public static final boolean REMAP_MINECRAFT = true;
    public static final String TARGET = "1.20.1-forge";

    public static boolean isClient() {
        return FMLLoader.getDist().isClient();
    }

    public static String version(String modId) {
        return FMLLoader.getLoadingModList().getMods().stream()
                .filter(mod -> mod.getModId().equals(modId))
                .map(mod -> mod.getVersion().toString())
                .findFirst()
                .orElse(null);
    }
}
