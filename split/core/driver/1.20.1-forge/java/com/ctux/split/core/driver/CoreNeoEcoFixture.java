package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.me.service.CraftingService;
import cn.dancingsnow.neoecoae.all.NEMultiBlocks;
import cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU;
import cn.dancingsnow.neoecoae.blocks.entity.NEBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationDriveBlockEntity;
import cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockContext;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockRotation;
import com.google.common.collect.ImmutableSet;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Server-only NeoEco L9 computation multiblock and real standalone job. */
final class CoreNeoEcoFixture implements CoreAddonFixture {
    private List<BlockPos> blocks;
    private final String variant;
    private OutputRequester requester;

    CoreNeoEcoFixture(String variant) { this.variant = variant; }

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (blocks == null) {
            var controller = terminal.offset(24, 10, 0);
            var context = new Blueprint(level, controller, Direction.NORTH);
            NEMultiBlocks.COMPUTATION_SYSTEM_L9.createLevel(context);
            if (context.blocks.isEmpty()) throw new IllegalStateException("NeoEco L9 blueprint is empty");
            var occupied = context.blocks.keySet().stream().filter(pos -> !level.isEmptyBlock(pos)).count();
            if (occupied != 0 && occupied != context.blocks.size())
                throw new IllegalStateException("NeoEco L9 blueprint is partially occupied");
            if (occupied == 0) context.blocks.forEach(level::setBlockAndUpdate);
            blocks = List.copyOf(context.blocks.keySet());
            return false;
        }
        var controller = blocks.stream().map(level::getBlockEntity)
                .filter(NEBlockEntity.class::isInstance).map(entity -> (NEBlockEntity<?, ?>) entity)
                .filter(entity -> entity.getClass().getName().equals(
                        "cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationSystemBlockEntity"))
                .findFirst().orElseThrow(() -> new IllegalStateException("NeoEco controller disappeared"));
        controller.rebuildMultiblock();
        if (!controller.isFormed()) return false;
        var cell = new ItemStack(CoreDriverPlatform.item("neoecoae:eco_computation_cell_l9"));
        blocks.stream().map(level::getBlockEntity).filter(ECOComputationDriveBlockEntity.class::isInstance)
                .map(ECOComputationDriveBlockEntity.class::cast).forEach(drive -> {
                    var installed = drive.getCellStack();
                    if (installed == null || installed.isEmpty()) drive.setCellStack(cell.copy());
                    installed = drive.getCellStack();
                    if (installed == null || !installed.is(cell.getItem()))
                        throw new IllegalStateException("NeoEco computation drive did not accept its L9 cell");
                });
        var endpoint = blocks.stream().filter(pos -> level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host &&
                CoreDriverCables.hasOpenSide(player, pos, host)).findFirst().orElse(null);
        if (endpoint == null) return false;
        var host = (IInWorldGridNodeHost) level.getBlockEntity(endpoint);
        CoreDriverCables.connect(player, terminal, endpoint, host);
        var addonNode = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        if (addonNode == null) return false;
        return addonNode.getGrid() == grid && cpu(player, grid, terminal) != null;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var cpus = grid.getCraftingService().getCpus().stream().filter(ECOCraftingCPU.class::isInstance).toList();
        return cpus.stream().filter(ICraftingCPU::isBusy).findFirst()
                .orElseGet(() -> cpus.stream().findFirst().orElse(null));
    }

    @Override public Object estimateScope(ICraftingCPU cpu) {
        return ((ECOCraftingCPU) cpu).getLogic();
    }

    @Override public java.util.UUID submit(ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        var current = grid.getCraftingService().getCpus().stream().filter(ECOCraftingCPU.class::isInstance)
                .filter(candidate -> !candidate.isBusy()).findFirst()
                .orElseThrow(() -> new IllegalStateException("NeoEco crafting service has no idle native CPU"));
        if (needsRequester()) requester = new OutputRequester(player, grid.getPivot(), (AEItemKey) output());
        var result = grid.getCraftingService().submitJob(plan, requester, current,
                false, IActionSource.ofPlayer(player));
        if (!result.successful()) throw new IllegalStateException("NeoEco standalone job rejected: " + result);
        if (requester != null) {
            if (result.link() == null) throw new IllegalStateException("NeoEco legacy requester link is absent");
            requester.link = result.link();
        }
        var active = grid.getCraftingService().getCpus().stream().filter(ECOCraftingCPU.class::isInstance)
                .filter(ICraftingCPU::isBusy).toList();
        if (active.size() != 1)
            throw new IllegalStateException("NeoEco submission has " + active.size() + " busy native CPUs");
        if (variant.equals("neoeco-external") && !CoreDriverPlatform.externalJobTracked(active.get(0)))
            throw new IllegalStateException("NeoEco 20.5 external caller did not enter Core's tracked bridge at submit");
        return currentJobId(active.get(0));
    }

    @Override public void restoreRequester(ServerPlayer player, IGrid grid, ICraftingCPU cpu) {
        if (!needsRequester()) return;
        var id = currentJobId(cpu);
        if (requester != null) {
            if (!id.equals(requester.link.getCraftingID()))
                throw new IllegalStateException("NeoEco saved requester link changed before player joined");
            requester.player = player;
            return;
        }
        attachRequester(player, grid, id);
    }

    @Override public void preJoinRestore(MinecraftServer server, BlockPos terminal, String expectedJobId) {
        if (!needsRequester() || requester != null) return;
        var level = server.overworld();
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost host)) return;
        var restoredGrid = Arrays.stream(Direction.values()).map(host::getGridNode)
                .filter(Objects::nonNull).map(node -> node.getGrid()).filter(Objects::nonNull)
                .findFirst().orElse(null);
        if (restoredGrid == null || restoredGrid.getPivot() == null) return;
        var active = restoredGrid.getCraftingService().getCpus().stream()
                .filter(ECOCraftingCPU.class::isInstance).filter(ICraftingCPU::isBusy).toList();
        if (active.size() != 1) return;
        var id = currentJobId(active.get(0));
        if (!id.toString().equals(expectedJobId))
            throw new IllegalStateException("NeoEco pre-join job ID differs from the held native job");
        attachRequester(null, restoredGrid, id);
        org.slf4j.LoggerFactory.getLogger("ae2craftingcoredriver")
                .info("CORE_DRIVER NeoEco pending requester rejoined before player login job={}", id);
    }

    private void attachRequester(ServerPlayer player, IGrid grid, java.util.UUID id) {
        requester = new OutputRequester(player, grid.getPivot(), (AEItemKey) output());
        var tag = CraftingCpuHelper.generateLinkData(id, false, true);
        var link = new CraftingLink(tag, requester);
        requester.link = link;
        if (!(grid.getCraftingService() instanceof CraftingService service))
            throw new IllegalStateException("NeoEco legacy requester cannot rejoin this crafting service");
        service.addLink(link);
    }

    @Override public void finish(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (needsRequester() && (requester == null || requester.delivered != amount()))
            throw new IllegalStateException("NeoEco legacy requester did not receive the native final output");
    }

    private boolean needsRequester() {
        return variant.equals("neoeco-pending");
    }

    @Override public java.util.UUID currentJobId(ICraftingCPU cpu) {
        if (!(cpu instanceof ECOCraftingCPU nativeCpu) || !cpu.isBusy())
            throw new IllegalStateException("NeoEco job ID requested from an idle or foreign CPU");
        var logic = nativeCpu.getLogic();
        try {
            java.lang.reflect.Method method;
            try { method = logic.getClass().getMethod("getProcessingJobId"); }
            catch (NoSuchMethodException older) { method = logic.getClass().getMethod("getCraftingJobId"); }
            var id = (java.util.UUID) method.invoke(logic);
            if (id == null) throw new IllegalStateException("Busy NeoEco CPU has no native job ID");
            var link = (appeng.api.networking.crafting.ICraftingLink)
                    logic.getClass().getMethod("getLastLink").invoke(logic);
            if (link != null && !id.equals(link.getCraftingID()))
                throw new IllegalStateException("NeoEco job ID and native link disagree");
            return id;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot read NeoEco native job ID", failure);
        }
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!(cpu instanceof ECOCraftingCPU) || cpu.getAvailableStorage() <= 0)
            throw new IllegalStateException("Selected CPU is not the NeoEco L9 CPU");
    }

    @Override public String owner() { return "neoecoae/" + variant; }

    private static final class OutputRequester implements ICraftingRequester {
        private ServerPlayer player;
        private final IGridNode node;
        private final AEItemKey output;
        private ICraftingLink link;
        private long delivered;

        private OutputRequester(ServerPlayer player, IGridNode node, AEItemKey output) {
            this.player = player;
            this.node = node;
            this.output = output;
        }

        @Override public IGridNode getActionableNode() { return node; }
        @Override public ImmutableSet<ICraftingLink> getRequestedJobs() {
            return link == null ? ImmutableSet.of() : ImmutableSet.of(link);
        }
        @Override public long insertCraftedItems(ICraftingLink current, AEKey what, long amount, Actionable mode) {
            if (player == null || current != link || !output.equals(what) || amount != 1 || delivered != 0 ||
                    player.getInventory().getFreeSlot() < 0) return 0;
            if (mode == Actionable.SIMULATE) return 1;
            if (!player.getInventory().add(output.toStack(1))) return 0;
            delivered = 1;
            return 1;
        }
        @Override public void jobStateChange(ICraftingLink current) { }
    }

    private static final class Blueprint extends MultiBlockContext {
        private final Level level;
        private final BlockPos controller;
        private final Direction facing;
        private final LinkedHashMap<BlockPos, BlockState> blocks = new LinkedHashMap<>();

        private Blueprint(Level level, BlockPos controller, Direction facing) {
            this.level = level;
            this.controller = controller;
            this.facing = facing;
            repeats = 1;
        }
        @Override public void setBlock(BlockPos pos, BlockState state) {
            var target = MultiBlockRotation.localToWorld(pos, controller, facing, false);
            blocks.put(target, MultiBlockRotation.rotateState(state, facing, false));
        }
        @Override public void setBlockEntity(BlockPos pos, BiFunction<BlockPos, BlockState, BlockEntity> factory) {
            throw new UnsupportedOperationException("NeoEco blueprint supplied an unexpected block entity");
        }
        @Override public Level getLevel() { return level; }
        @Override public List<BlockPos> allBlocks() { return List.copyOf(blocks.keySet()); }
        @Override public boolean isFormed() { return false; }
    }
}
