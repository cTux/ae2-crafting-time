package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import java.util.HashSet;
import java.util.Set;

/** Finds full-output incidents without invoking player notification code. */
public final class CoreSpaceProbe {
    public static Set<ProfileKey> spaceKeys(IGrid grid, Object logic) {
        var keys = new HashSet<ProfileKey>();
        if (grid == null || !ServerOptionsRuntime.enabled(OptionFeature.NO_SPACE_DETECTION)) return keys;
        var outputs = NoSpaceProbe.stuckKeys(logic);
        if (outputs.isEmpty()) return keys;
        var networkId = ProfilerBridge.networkId(grid);
        for (var aeKey : outputs) {
            if (aeKey != null) keys.add(ProfilerBridge.key(networkId, aeKey));
        }
        return keys;
    }

    private CoreSpaceProbe() { }
}
