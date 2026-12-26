package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import gripe._90.appliede.AppliedE;
import gripe._90.appliede.part.EMCModulePart;
import java.math.BigInteger;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;
import moze_intel.projecte.api.proxy.ITransmutationProxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** AppliedE's own EMC module supplies the output; no vanilla furnace pattern is used. */
final class CoreAppliedEFixture implements CoreAddonFixture {
    private EMCModulePart module;
    private IKnowledgeProvider knowledge;
    private BigInteger startingEmc;
    private int readinessTicks;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (!(level.getBlockEntity(terminal) instanceof IPartHost host)) return false;
        var target = AEItemKey.of(Items.FURNACE);
        if (module == null) {
            knowledge = ITransmutationProxy.INSTANCE.getKnowledgeProviderFor(player.getUUID());
            if (knowledge == null) throw new IllegalStateException("ProjectE player knowledge is unavailable");
            knowledge.addKnowledge(target.toStack());
            knowledge.setEmc(knowledge.getEmc().add(BigInteger.valueOf(1_000_000)));
            knowledge.sync(player);
            startingEmc = knowledge.getEmc();
            var item = AppliedE.EMC_MODULE.get();
            var side = Direction.UP;
            if (!level.isEmptyBlock(terminal.above()) || host.getPart(side) != null ||
                    !host.canAddPart(new ItemStack(item), side))
                throw new IllegalStateException("Upper AE2 cable face is unavailable for AppliedE EMC module");
            var attached = host.addPart((IPartItem<?>) item, side, player);
            if (!(attached instanceof EMCModulePart emc))
                throw new IllegalStateException("AppliedE EMC module was not attached");
            module = emc;
            return false;
        }
        var node = module.getGridNode();
        if (node != null && node.isActive() && node.getGrid() == grid) {
            grid.getCraftingService().refreshNodeCraftingProvider(node);
            if (!module.getAvailablePatterns().isEmpty() &&
                    grid.getCraftingService().getCraftingFor(target).size() == 1 &&
                    grid.getCraftingService().isCraftable(target)) return true;
        }
        if (++readinessTicks >= 200)
            throw new IllegalStateException("AppliedE module did not expose its native pattern: node=" +
                    (node != null) + " active=" + (node != null && node.isActive()) +
                    " same_grid=" + (node != null && node.getGrid() == grid) +
                    " module_patterns=" + module.getAvailablePatterns().size() +
                    " target_patterns=" + grid.getCraftingService().getCraftingFor(target).size() +
                    " known=" + knowledge.hasKnowledge(target.toStack()) +
                    " emc=" + knowledge.getEmc());
        return false;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public AEKey output() { return AEItemKey.of(Items.FURNACE); }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) { }
    @Override public void verify(ICraftingCPU cpu) {
        if (module == null || knowledge == null)
            throw new IllegalStateException("AppliedE EMC module was not connected");
    }
    @Override public void finish(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (knowledge.getEmc().compareTo(startingEmc) >= 0)
            throw new IllegalStateException("AppliedE job finished without consuming its EMC supply");
    }
    @Override public String owner() { return "appliede/emc-module"; }
}
