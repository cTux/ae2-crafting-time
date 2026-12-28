package com.ctux.ae2craftingtime.mc1201;

import net.minecraft.world.level.Level;

final class ProfilerPlatform {
    static final boolean TRINITY = false;
    static final boolean DETACHED_RECOVERY = false;
    static final boolean EXTERNAL_JOBS = false;

    static String dimension(Level level) {
        return level.dimension().identifier().toString();
    }

    private ProfilerPlatform() {
    }
}
