package com.ctux.ae2craftingtime.mc1201;

import appeng.api.stacks.AEKey;

public final class LegacyOutput {
    private LegacyOutput() {}

    public static String id(AEKey key) {
        // AE2 11 defaults to minecraft:unknown for keys such as Applied Mekanistics gases.
        var id = key.getId();
        if (id.equals(UNKNOWN)
                && key.getPrimaryKey()
                        instanceof net.minecraftforge.registries.IForgeRegistryEntry<?> entry
                && entry.getRegistryName() != null) {
            return entry.getRegistryName().toString();
        }
        return id.toString();
    }

    private static final net.minecraft.resources.ResourceLocation UNKNOWN =
            new net.minecraft.resources.ResourceLocation("minecraft", "unknown");
}
