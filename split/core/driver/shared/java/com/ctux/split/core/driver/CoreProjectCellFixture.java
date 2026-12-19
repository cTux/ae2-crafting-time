package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import java.util.Arrays;
import java.math.BigInteger;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** The furnace crafting job draws all cobblestone through ProjectCell's EMC cell. */
final class CoreProjectCellFixture implements CoreAddonFixture {
    private boolean configured;
    private long remainingInput = -1;
    private BigInteger emcBeforeJob;
    private boolean emcDebited;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var providerPos = terminal.east(4);
        var assemblerPos = providerPos.above();
        if (!(level.getBlockEntity(providerPos) instanceof PatternProviderBlockEntity provider) ||
                !(level.getBlockEntity(terminal.east(2)) instanceof DriveBlockEntity drive)) return false;
        if (!configured) {
            if (!level.isEmptyBlock(assemblerPos)) throw new IllegalStateException("ProjectCell assembler area is occupied");
            CoreDriverPlatform.placeQualified(player, assemblerPos, "ae2:molecular_assembler");
            CoreDriverPlatform.furnaceCraftingPattern(player, provider);
            var inventory = drive.getInternalInventory();
            if (!inventory.getStackInSlot(1).isEmpty())
                throw new IllegalStateException("ProjectCell drive slot is occupied");
            try {
                var factory = Class.forName("com.ctux.split.core.driver.CoreProjectCellOwner");
                inventory.setItemDirect(1, (net.minecraft.world.item.ItemStack)
                        factory.getDeclaredMethod("cell", ServerPlayer.class).invoke(null, player));
            } catch (ReflectiveOperationException | LinkageError failure) {
                throw new IllegalStateException("ProjectCell owner component API is unavailable", failure);
            }
            configured = true;
            return false;
        }
        var cell = CoreDriverPlatform.cell(drive, 1);
        if (cell == null) return false;
        if (!java.util.Set.of("com.example.examplemod.ae2.EMCMEStorage",
                "com.gmr.projectcell.ae2.EMCMEStorage").contains(cell.getClass().getName()))
            throw new IllegalStateException("ProjectCell EMC storage was not mounted: " + cell.getClass().getName());
        var cobble = AEItemKey.of(Items.COBBLESTONE);
        var source = IActionSource.ofPlayer(player);
        var available = cell.extract(cobble, 64, Actionable.SIMULATE, source);
        if (available < 64) {
            var inserted = cell.insert(cobble, 64 - available, Actionable.MODULATE, source);
            if (inserted != 64 - available)
                throw new IllegalStateException("ProjectCell EMC cell rejected its native input");
            grid.getStorageService().invalidateCache();
        }
        remainingInput = cell.extract(cobble, 64, Actionable.SIMULATE, source);
        if (!(level.getBlockEntity(assemblerPos) instanceof IInWorldGridNodeHost assembler)) return false;
        var providerNode = provider.getMainNode().getNode();
        var assemblerNode = Arrays.stream(Direction.values()).map(assembler::getGridNode)
                .filter(Objects::nonNull).findFirst().orElse(null);
        if (providerNode == null || assemblerNode == null) return false;
        if (assemblerNode.getGrid() != grid) GridHelper.createConnection(providerNode, assemblerNode);
        return assemblerNode.isActive() && assemblerNode.getGrid() == grid &&
                cell.extract(cobble, 64, Actionable.SIMULATE, source) == 64 &&
                grid.getCraftingService().isCraftable(AEItemKey.of(Items.FURNACE));
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public java.util.UUID submit(ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        emcBeforeJob = emc(player);
        var job = CoreAddonFixture.super.submit(player, grid, cpu, plan);
        observeDebit(player);
        return job;
    }
    @Override public AEKey output() { return AEItemKey.of(Items.FURNACE); }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) { observeDebit(player); }
    @Override public void finish(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (remainingInput < 64 || !emcDebited)
            throw new IllegalStateException("ProjectCell EMC source did not supply crafting input: initial_items="
                    + remainingInput + " emc_before=" + emcBeforeJob + " emc_after=" + emc(player));
    }
    private void observeDebit(ServerPlayer player) {
        if (emcBeforeJob != null && emc(player).compareTo(emcBeforeJob) < 0) emcDebited = true;
    }
    private static BigInteger emc(ServerPlayer player) {
        try {
            var proxyType = Class.forName("moze_intel.projecte.api.proxy.ITransmutationProxy");
            var proxy = proxyType.getField("INSTANCE").get(null);
            var knowledge = proxyType.getMethod("getKnowledgeProviderFor", java.util.UUID.class)
                    .invoke(proxy, player.getUUID());
            if (knowledge == null) throw new IllegalStateException("ProjectCell owner knowledge is unavailable");
            var knowledgeType = Class.forName("moze_intel.projecte.api.capabilities.IKnowledgeProvider");
            return (BigInteger) knowledgeType.getMethod("getEmc").invoke(knowledge);
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new IllegalStateException("ProjectCell owner EMC API is unavailable", failure);
        }
    }
    @Override public void verify(ICraftingCPU cpu) {
        if (!configured) throw new IllegalStateException("ProjectCell EMC source was not configured");
    }
    @Override public String owner() { return "projectcell/emc-storage"; }
}
