package com.ctux.monitor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class MonitorBlock extends Block implements EntityBlock {
    MonitorBlock(Properties props) { super(props.strength(3)); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MonitorEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : (world, pos, current, entity) -> {
            var node = ((MonitorEntity) entity).node;
            if (!node.isReady()) node.create(world, pos);
        };
    }

    // Forge 1.18.2 through 1.20.1 dispatches BlockState.use here. Drop this when moving to useWithoutItem.
    @SuppressWarnings("deprecation")
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide()) MonitorHost.open(player, pos);
        return InteractionResult.SUCCESS;
    }
}
