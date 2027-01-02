package com.ctux.split.core;

import net.minecraftforge.fml.common.Mod;

@Mod("ae2craftingcore")
public final class Bootstrap {
    public Bootstrap() {
        appeng.api.networking.GridServices.register(
                com.ctux.split.core.internal.GridIssues.class,
                com.ctux.split.core.internal.GridIssues.class);
    }
}
