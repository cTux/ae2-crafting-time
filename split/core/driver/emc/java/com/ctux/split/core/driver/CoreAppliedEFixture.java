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
import java.util.Arrays;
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
            var side = Arrays.stream(Direction.values()).filter(direction -> host.getPart(direction) == null &&
                    host.canAddPart(new ItemStack(item), direction)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No free AE2 cable side for AppliedE EMC module"));
            var attached = host.addPart((IPartItem<?>) item, side, player);
            if (!(attached instanceof EMCModulePart emc))
                throw new IllegalStateException("AppliedE EMC module was not attached");
            module = emc;
            return false;
        }
        var node = module.getGridNode();
        if (node == null || !node.isActive() || node.getGrid() != grid) return false;
        grid.getCraftingService().refreshNodeCraftingProvider(node);
        return !module.getAvailablePatterns().isEmpty() &&
                grid.getCraftingService().getCraftingFor(target).size() == 1 &&
                grid.getCraftingService().isCraftable(target);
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
