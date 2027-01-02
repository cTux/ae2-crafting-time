package com.ctux.ae2craftingtime.integration;

import net.neoforged.fml.loading.FMLLoader;

/** Early loader metadata only; never accesses the late runtime ModList. */
public final class IntegrationPlatform {
    private IntegrationPlatform() {}

    public static final boolean REMAP_MINECRAFT = false;
    public static final String TARGET = "1.21.1-neoforge";

    public static boolean isClient() {
        return FMLLoader.getDist().isClient();
    }

    public static String version(String modId) {
        if (modId.equals("data_energistics_trinity_ui")) modId = "data_energistics";
        var lookup = modId;
        return FMLLoader.getLoadingModList().getMods().stream()
                .filter(mod -> mod.getModId().equals(lookup))
                .map(mod -> mod.getVersion().toString())
                .findFirst()
                .orElse(null);
    }
}
