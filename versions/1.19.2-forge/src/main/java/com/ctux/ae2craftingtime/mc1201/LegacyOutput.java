package com.ctux.ae2craftingtime.mc1201;

import appeng.api.stacks.AEKey;

public final class LegacyOutput {
    private LegacyOutput() {}

    public static String id(AEKey key) {
        return key.getId().toString();
    }
}
