package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.storage.data.IAEItemStack;
import com.ctux.ae2craftingtime.core.CraftProfiler;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.TtcAccuracyTracker;
import com.ctux.backport.core.Settings;
import com.ctux.backport.core.mixin.GridAccess;
import com.ctux.split.core.internal.Incidents;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class NetworkHistory extends SavedData {
    private static final String ID = "ae2craftingcore_jobs";
    public final CraftProfiler profiler = new CraftProfiler(32);
    public final CraftProfiler recipes = new CraftProfiler(32);
    public final TtcAccuracyTracker accuracy =
            new TtcAccuracyTracker(Settings.server().maxSamples());
    public final Incidents incidents = new Incidents();

    private NetworkHistory() {
        super(ID);
        profiler.configure(Settings.server());
        recipes.configure(Settings.server());
    }

    public boolean reset(ProfileKey key) {
        if (!recipes.clearSamples(key)) return false;
        profiler.clearSamples(key);
        accuracy.clear(key);
        setDirty();
        return true;
    }

    public static NetworkHistory of(IGrid grid) {
        ServerLevel level = (ServerLevel) grid.getPivot().getWorld();
        return of(level);
    }

    public static NetworkHistory of(ServerLevel level) {
        return level.getServer()
                .overworld()
                .getDataStorage()
                .computeIfAbsent(NetworkHistory::new, ID);
    }

    public static ProfileKey key(IGrid grid, IAEItemStack stack) {
        return new ProfileKey(network(grid), Registry.ITEM.getKey(stack.getItem()).toString());
    }

    public static String network(IGrid grid) {
        return "ae2:" + ((GridAccess) grid).ctuxStorage().getID();
    }

    @Override
    public void load(CompoundTag tag) {
        if (!Settings.enabled(OptionFeature.SAVE_HISTORY)) return;
        incidents.load(tag.getCompound("incidents"));
        profiler.loadSamples(PersistedSamplesTag.readOutputs(tag.getList("outputs", 10)));
        recipes.loadSamples(PersistedSamplesTag.readOutputs(tag.getList("recipes", 10)));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (!Settings.enabled(OptionFeature.SAVE_HISTORY)) return tag;
        tag.put("incidents", incidents.save());
        tag.put("outputs", PersistedSamplesTag.writeOutputs(profiler.snapshotSamples()));
        tag.put("recipes", PersistedSamplesTag.writeOutputs(recipes.snapshotSamples()));
        return tag;
    }
}
