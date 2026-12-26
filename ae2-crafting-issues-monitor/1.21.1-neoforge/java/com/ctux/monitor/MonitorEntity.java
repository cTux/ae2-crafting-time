package com.ctux.monitor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

public final class MonitorEntity extends MonitorHost {
    MonitorEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override public void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        node.loadFromNBT(tag);
    }

    @Override protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        node.saveToNBT(tag);
    }
}
