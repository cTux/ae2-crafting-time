package com.ctux.ae2craftingtime.testdriver;

import appeng.api.networking.IInWorldGridNodeHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class NetworkAnalyserCheck {
    static ItemStack link(ServerPlayer player, FixtureMarker marker, ItemStack stack) {
        var terminal = marker.terminal();
        var pos = new BlockPos(terminal.x(), terminal.y(), terminal.z());
        var face = Direction.valueOf(terminal.face());
        var host = (IInWorldGridNodeHost) player.level().getBlockEntity(pos);
        var node = host.getGridNode(face);
        if (node == null || !node.isActive()) throw new IllegalStateException("Inactive analyser terminal");
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return stack;
    }

    static boolean populated() {
        try {
            var handler = Class.forName("com.glodblock.github.ae2netanalyser.client.render.NetworkDataHandler");
            var data = handler.getMethod("pullData").invoke(null);
            return data != null && ((Object[]) data.getClass().getField("nodes").get(data)).length > 0;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot read analyser network data", error);
        }
    }
}
