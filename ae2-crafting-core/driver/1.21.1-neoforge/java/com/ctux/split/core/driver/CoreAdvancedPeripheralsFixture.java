package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.blockentity.crafting.CraftingBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.ObjectArguments;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.shared.computer.blocks.AbstractComputerBlockEntity;
import de.srendi.advancedperipherals.common.addons.ae2.AECraftJob;
import de.srendi.advancedperipherals.common.blocks.blockentities.MEBridgeEntity;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/** NeoForge AP's asynchronous craftItem result is checked before Core observes completion. */
final class CoreAdvancedPeripheralsFixture implements CoreAddonFixture {
    private BlockPos bridgePos;
    private MEBridgeEntity bridge;
    private AbstractComputerBlockEntity computer;
    private IComputerAccess attached;

    @Override
    public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = player.serverLevel();
        if (bridgePos == null) {
            bridgePos = terminal.above();
            if (!level.isEmptyBlock(bridgePos) || !level.isEmptyBlock(bridgePos.above()))
                throw new IllegalStateException("ME Bridge fixture space is occupied");
            CoreDriverPlatform.placeQualified(player, bridgePos, "advancedperipherals:me_bridge");
            CoreDriverPlatform.placeQualified(
                    player, bridgePos.above(), "computercraft:computer_advanced");
            return false;
        }
        if (!(level.getBlockEntity(bridgePos) instanceof MEBridgeEntity found)
                || !(level.getBlockEntity(bridgePos.above())
                        instanceof AbstractComputerBlockEntity pc))
            throw new IllegalStateException("AP bridge/computer entities are missing");
        bridge = found;
        computer = pc;
        computer.createServerComputer().turnOn();
        var node = bridge.getActionableNode();
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost host) || node == null)
            return false;
        var anchor =
                Arrays.stream(Direction.values())
                        .map(host::getGridNode)
                        .filter(java.util.Objects::nonNull)
                        .findFirst()
                        .orElse(null);
        if (anchor == null) return false;
        if (node.getGrid() != grid) GridHelper.createConnection(anchor, node);
        computer.updateInputsImmediately();
        var peripheral = bridge.getPeripheral();
        attached = null;
        peripheral.forEachConnectedComputers(access -> attached = access);
        return node.getGrid() == grid && peripheral.isConnected() && attached != null;
    }

    @Override
    public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream()
                .filter(candidate -> !candidate.isBusy())
                .findFirst()
                .orElse(null);
    }

    @Override
    public java.util.UUID submit(
            ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        if (plan.simulation() || bridge == null || computer == null || attached == null)
            throw new IllegalStateException("AP peripheral is not ready for a complete job");
        var storage =
                (CraftingBlockEntity)
                        player.serverLevel().getBlockEntity(bridgePos.below().west(2));
        storage.setName("AE2 Crafting Core ME Bridge CPU");
        try {
            var result =
                    bridge.getPeripheral()
                            .craftItem(
                                    attached,
                                    new ObjectArguments(
                                            Map.of("name", "minecraft:smooth_stone", "count", 1L),
                                            storage.getCluster().getName().getString()));
            if (!(result.getResult()[0] instanceof AECraftJob job) || job.hasErrorOccurred())
                throw new IllegalStateException(
                        "ME Bridge rejected job: " + Arrays.toString(result.getResult()));
        } catch (LuaException failure) {
            throw new IllegalStateException("ME Bridge craftItem failed", failure);
        }
        return null; // AP owns its asynchronous link; this case does not run saved-job recovery.
    }

    @Override
    public String owner() {
        return "advancedperipherals/me-bridge";
    }
}
