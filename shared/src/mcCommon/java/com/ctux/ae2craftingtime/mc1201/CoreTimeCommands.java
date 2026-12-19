package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.PacketLimits;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.TtcAccuracyStats;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Authorized current-menu command operations retained by Core. */
public final class CoreTimeCommands {
    public record Details(ProfileStats stats, Optional<TtcAccuracyStats> accuracy) { }
    private static ProfileKey key(ServerPlayer player, String outputId) {
        var context = CoreMenuAccess.current(player);
        return context == null ? null : new ProfileKey(ProfilerBridge.networkId(context.grid()),
                PacketLimits.checkedOutputId(outputId));
    }
    public static Optional<Details> details(ServerPlayer player, String outputId) {
        var key = key(player, outputId);
        if (key == null) return Optional.empty();
        return ProfilerBridge.stats(key).map(stats -> new Details(stats, ProfilerBridge.accuracy(key)));
    }
    public static boolean reset(ServerPlayer player, String outputId) {
        var key = key(player, outputId);
        return key != null && ProfilerBridge.stats(key).isPresent() && ProfilerBridge.clearStats(key);
    }
    private CoreTimeCommands() { }
}
