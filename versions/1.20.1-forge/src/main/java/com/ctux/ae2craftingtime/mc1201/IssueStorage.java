package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.*;
import net.minecraft.nbt.CompoundTag;

abstract class IssueStorage implements IGridServiceProvider {
    static final String PREFIX = "ae2craftingtime:issues_v1_";
    abstract void read(CompoundTag tag);
    abstract void write(CompoundTag tag);

    static byte[] bytes(CompoundTag tag, String key) {
        return tag.getByteArray(key);
    }

    private final IGrid grid;
    IssueStorage(IGrid grid) {
        this.grid = grid;
    }

    // AE2 15.4 dispatches the node callbacks. The minimum 15.0 API only declares grid storage.
    public void addNode(IGridNode node, CompoundTag tag) {
        read(tag);
    }

    public void saveNodeData(IGridNode node, CompoundTag tag) {
        if (node == grid.getPivot()) write(tag);
    }

    @Override public void onJoin(IGridStorage storage) {
        read(storage.dataObject());
    }

    @Override public void populateGridStorage(IGridStorage storage) {
        write(storage.dataObject());
    }
}
