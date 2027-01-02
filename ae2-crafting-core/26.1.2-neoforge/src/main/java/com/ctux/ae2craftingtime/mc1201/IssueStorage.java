package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridServiceProvider;
import net.minecraft.nbt.CompoundTag;

abstract class IssueStorage implements IGridServiceProvider {
    static final String PREFIX = "ae2craftingtime:issues_v1_";

    abstract void read(CompoundTag tag);

    abstract void write(CompoundTag tag);

    static byte[] bytes(CompoundTag tag, String key) {
        return tag.getByteArray(key).orElseGet(() -> new byte[0]);
    }

    private final IGrid grid;

    IssueStorage(IGrid grid) {
        this.grid = grid;
    }

    @Override
    public void addNode(IGridNode node, CompoundTag tag) {
        read(tag);
    }

    @Override
    public void saveNodeData(IGridNode node, CompoundTag tag) {
        if (node == grid.getPivot()) write(tag);
    }
}
