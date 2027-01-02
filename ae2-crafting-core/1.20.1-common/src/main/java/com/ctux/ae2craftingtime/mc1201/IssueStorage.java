package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridServiceProvider;
import appeng.api.networking.IGridStorage;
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

    // AE2 15.1+ dispatches node callbacks. Only the two grid callbacks below work on 15.0.10.
    // Remove them and their removal warnings when the minimum supports node storage.
    public void addNode(IGridNode node, CompoundTag tag) {
        read(tag);
    }

    public void saveNodeData(IGridNode node, CompoundTag tag) {
        if (node == grid.getPivot()) write(tag);
    }

    @SuppressWarnings("removal")
    @Override
    public void onJoin(IGridStorage storage) {
        read(storage.dataObject());
    }

    @SuppressWarnings("removal")
    @Override
    public void populateGridStorage(IGridStorage storage) {
        write(storage.dataObject());
    }
}
