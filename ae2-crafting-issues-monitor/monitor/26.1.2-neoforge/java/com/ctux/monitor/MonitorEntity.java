package com.ctux.monitor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

public final class MonitorEntity extends MonitorHost {
    MonitorEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override public void loadAdditional(net.minecraft.world.level.storage.ValueInput tag) {
        super.loadAdditional(tag);
        node.deserialize(tag);
    }

    @Override protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput tag) {
        super.saveAdditional(tag);
        node.serialize(tag);
    }
}
