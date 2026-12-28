package com.ctux.ae2craftingtime.mc1201;

import net.minecraft.world.level.Level;

final class ProfilerPlatform {
    static final boolean TRINITY = true;
    static final boolean DETACHED_RECOVERY = true;
    static final boolean EXTERNAL_JOBS = true;

    static String dimension(Level level) {
        return level.dimension().location().toString();
    }

    private ProfilerPlatform() {
    }
}
