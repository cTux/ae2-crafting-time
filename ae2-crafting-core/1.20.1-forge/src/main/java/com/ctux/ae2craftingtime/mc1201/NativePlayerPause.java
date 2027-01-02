package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.crafting.ICraftingLink;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.OptionFeature;
import java.util.UUID;

/** Native addons persist the player flag themselves. Do not touch engine suspension. */
public interface NativePlayerPause extends CraftingSuspensionAccess {
    boolean hasJob();

    ICraftingLink getLastLink();

    void ae2craftingtime$pausePlayer(boolean paused);

    @Override
    default UUID ae2craftingtime$jobId() {
        var link = hasJob() ? getLastLink() : null;
        return link == null ? CraftingSuspension.NO_JOB : link.getCraftingID();
    }

    @Override
    default boolean ae2craftingtime$setSuspended(boolean desired) {
        if (!hasJob()
                || !ServerOptionsRuntime.enabled(OptionFeature.CRAFTING_SUSPENSION)
                || ae2craftingtime$suspended() == desired) return false;
        ae2craftingtime$pausePlayer(desired);
        return ae2craftingtime$suspended() == desired;
    }

    default void ae2craftingtime$syncPause() {
        boolean paused = ae2craftingtime$suspended();
        if (paused && !ServerOptionsRuntime.enabled(OptionFeature.CRAFTING_SUSPENSION)) {
            ae2craftingtime$pausePlayer(false);
            return;
        }
        var server = ProfilerBridge.recoveryServer();
        if (server != null && ProfilerBridge.isSuspended(this) != paused)
            ProfilerBridge.setSuspended(this, paused, server.overworld().getGameTime(), server);
    }

    static Object emptyTick(Object logic) {
        try {
            return Class.forName(
                            logic.getClass().getName() + "$TickUsage",
                            true,
                            logic.getClass().getClassLoader())
                    .getField("EMPTY")
                    .get(null);
        } catch (ReflectiveOperationException impossible) {
            throw new IllegalStateException(
                    "Missing qualified Lightning Tech TickUsage", impossible);
        }
    }
}
