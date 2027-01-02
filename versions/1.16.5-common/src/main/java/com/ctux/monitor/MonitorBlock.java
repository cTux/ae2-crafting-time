package com.ctux.monitor;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.util.AEPartLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.BlockHitResult;

public final class MonitorBlock extends Block {
    public MonitorBlock() {
        super(Properties.of(Material.METAL).strength(2));
    }

    static IGrid grid(Player player, BlockPos pos) {
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64
                || !(player.level.getBlockState(pos).getBlock() instanceof MonitorBlock))
            return null;
        for (Direction direction : Direction.values()) {
            var neighbor = pos.relative(direction);
            if (!player.level.hasChunkAt(neighbor)
                    || !(player.level.getBlockEntity(neighbor) instanceof IGridHost host)) continue;
            var node = host.getGridNode(AEPartLocation.fromFacing(direction.getOpposite()));
            if (node == null || !node.isActive()) continue;
            var grid = node.getGrid();
            ISecurityGrid security = grid.getCache(ISecurityGrid.class);
            if (security.hasPermission(player, SecurityPermissions.CRAFT)) return grid;
        }
        return null;
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level world,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (!world.isClientSide) {
            var grid = grid(player, pos);
            if (grid == null) return InteractionResult.FAIL;
            player.openMenu(
                    new SimpleMenuProvider(
                            (id, inv, owner) -> new MonitorMenu(id, inv, pos, grid),
                            new TranslatableComponent("block.ae2issuesmonitor.monitor")));
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
}
