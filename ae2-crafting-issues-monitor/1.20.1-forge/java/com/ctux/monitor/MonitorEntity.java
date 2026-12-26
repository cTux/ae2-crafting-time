package com.ctux.monitor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

public final class MonitorEntity extends MonitorHost {
    MonitorEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        node.loadFromNBT(tag);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        node.saveToNBT(tag);
    }
}
