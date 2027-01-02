package com.ctux.split.core;

import appeng.api.networking.GridServices;
import com.ctux.split.core.internal.GridIssues;
import net.fabricmc.api.ModInitializer;

public final class FabricCore implements ModInitializer {
    @Override
    public void onInitialize() {
        GridServices.register(GridIssues.class, GridIssues.class);
    }
}
