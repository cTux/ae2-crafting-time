package com.ctux.monitor;

import appeng.api.networking.*;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public abstract class MonitorHost extends BlockEntity implements IInWorldGridNodeHost {
    public final IManagedGridNode node = MonitorAccess.createNode(this)
            .setInWorldNode(true).setExposedOnSides(EnumSet.allOf(Direction.class))
            .setVisualRepresentation(getBlockState().getBlock()).setIdlePowerUsage(0.5);

    MonitorHost(BlockPos pos, BlockState state) {
        super(MonitorMod.entity(), pos, state);
    }

    @Override public IGridNode getGridNode(Direction side) {
        return node.getNode();
    }

    @Override public void setRemoved() {
        node.destroy();
        super.setRemoved();
    }

    boolean canUse(Player player) {
        return !isRemoved() && level == MonitorAccess.level(player) && !player.isSpectator()
                && worldPosition.closerToCenterThan(player.position(), 8)
                && level.getBlockEntity(worldPosition) == this && level.mayInteract(player, worldPosition)
                && node.isReady() && node.isActive() && node.getGrid() != null && MonitorAccess.allowed(node.getGrid(), player);
    }

    public static void open(Player player, BlockPos pos) {
        if (MonitorAccess.level(player).getBlockEntity(pos) instanceof MonitorEntity host && host.canUse(player)) {
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new MonitorMenu(id, inv, host),
                    Component.translatable("block.ae2issuesmonitor.monitor")));
        }
    }
}
