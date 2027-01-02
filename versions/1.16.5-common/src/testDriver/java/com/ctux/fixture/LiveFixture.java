package com.ctux.fixture;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.AEPartLocation;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.me.crafting.CraftingCPUScreen;
import appeng.container.ContainerLocator;
import appeng.container.ContainerOpener;
import appeng.container.me.crafting.CraftConfirmContainer;
import appeng.container.me.crafting.CraftingCPUContainer;
import appeng.core.Api;
import appeng.items.misc.EncodedPatternItem;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.PlayerSource;
import appeng.tile.misc.InterfaceTileEntity;
import appeng.tile.storage.ChestTileEntity;
import appeng.util.item.AEItemStack;
import com.ctux.ae2craftingtime.api.ExternalCpuProfiling;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.JobView;
import com.ctux.backport.core.Settings;
import com.ctux.backport.time.TimeDisplay;
import com.ctux.backport.time.Timing;
import com.ctux.monitor.MonitorScreen;
import java.io.File;
import java.util.Arrays;
import java.util.concurrent.Future;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class LiveFixture {
    private static final String WORLD = "ae2ct-1165-fixture";
    private static final boolean REMOTE = Boolean.getBoolean("ae2ct.loopback");
    private static volatile boolean started;
    private static int serverPaused;
    private static int stalledAt;
    private static int locating;
    private static boolean recovered;
    private static long pausedRemaining;
    private static volatile boolean done;
    private static boolean dispatched;
    private static int storageTicks;
    private static final boolean MINIMAL = Boolean.getBoolean("ae2ct.minimal") && !REMOTE;
    private static final boolean SAWMILL = Boolean.getBoolean("ae2ct.sawmill") && !REMOTE;
    private static int loopTicks;
    private static int variantTicks;
    private static int terminalTicks;
    private static volatile boolean terminalVerified;
    private static volatile boolean guide;
    private static int ticks;
    private static volatile int bookTicks;
    private static volatile int monitorTicks;
    private static boolean opened;
    private static int confirmAt;
    private static int resetAt;
    private static final boolean CHECK_CLICKS = Boolean.getBoolean("ae2ct.clicks") && !REMOTE;
    private static BlockPos base;
    private static Future<ICraftingJob> plan;
    private static final boolean TWO_CPUS = Boolean.getBoolean("ae2ct.cpus") && !REMOTE;
    private static Future<ICraftingJob> parallel;
    private static volatile boolean secondStarted;
    private static boolean switched;
    private static java.util.UUID firstJob;
    private static volatile int selecting;
    private static ICraftingLink link;
    private static volatile int completed;
    private static int pausedTicks;
    private static volatile int pauseStep;
    private static IActionSource source;
    private static IGrid grid;

    private LiveFixture() {}

    static final class Client {
        private static int settingsTicks;
        private static int waitingForSnapshot;
        private static boolean planOrder;
        private static boolean statusOrder;

        static boolean sort(Minecraft client, boolean plan) {
            if (!TimeDisplay.sortable(plan)) return false;
            for (Object element : client.screen.children()) {
                if (!(element instanceof Button)) continue;
                Button button = (Button) element;
                int before = TimeDisplay.order(plan);
                if (!button.visible
                        || !button.getMessage()
                                .getString()
                                .equals(TimeDisplay.sortLabel(plan).getString())) continue;
                button.onPress();
                if (TimeDisplay.order(plan) != (before + 1) % 3)
                    throw new AssertionError("Sort mode did not change");
                System.out.println("FIXTURE sorted " + (plan ? "plan" : "status"));
                return true;
            }
            return false;
        }

        static void tick() {
            Minecraft client = Minecraft.getInstance();
            if (!MINIMAL) {
                if (TWO_CPUS
                        && secondStarted
                        && client.screen
                                instanceof appeng.client.gui.me.crafting.CraftingStatusScreen
                        && TimeDisplay.cpuSortable()
                        && ++selecting == 27) {
                    for (Object child : client.screen.children()) {
                        if (child instanceof Button button
                                && button.visible
                                && button.getMessage().getString().equals("CPU: AE2")) {
                            button.onPress();
                            if (!TimeDisplay.chooseCpu(false))
                                throw new AssertionError("No sorted CPU request");
                            System.out.println("FIXTURE CPU sort clicked");
                            break;
                        }
                    }
                }
                if (!terminalVerified
                        && client.player != null
                        && client.player.containerMenu
                                instanceof appeng.container.me.items.ItemTerminalContainer) {
                    var lines = new java.util.ArrayList<net.minecraft.network.chat.Component>();
                    TimeDisplay.row(lines, new ItemStack(Items.OAK_PLANKS), 1);
                    if (!lines.isEmpty()
                            && !lines.get(0)
                                    .getString()
                                    .equals(
                                            new net.minecraft.network.chat.TranslatableComponent(
                                                            "ae2craftingtime.learning")
                                                    .getString())) {
                        terminalVerified = true;
                        System.out.println("FIXTURE terminal estimate " + lines.get(0).getString());
                    }
                }
                if (!planOrder && client.screen instanceof CraftConfirmScreen)
                    planOrder = sort(client, true);
                if (!statusOrder && client.screen instanceof CraftingCPUScreen)
                    statusOrder = sort(client, false);
                if (REMOTE && client.screen instanceof CraftConfirmScreen) completed = 1;
                if (completed == 1
                        && client.screen instanceof CraftingCPUScreen
                        && TimeDisplay.canSuspend()) {
                    boolean paused = TimeDisplay.suspended();
                    if (pauseStep == 0 && !paused
                            || pauseStep == 1 && paused && ++pausedTicks >= 60) {
                        String label =
                                I18n.get(
                                        paused
                                                ? "gui.ae2craftingtime.resume"
                                                : "gui.ae2craftingtime.suspend");
                        for (Object child : client.screen.children()) {
                            if (child instanceof Button) {
                                Button button = (Button) child;
                                if (button.visible
                                        && button.active
                                        && button.getMessage().getString().equals(label)) {
                                    button.onPress();
                                    pauseStep++;
                                    System.out.println("FIXTURE pressed " + label);
                                    break;
                                }
                            }
                        }
                    } else if (pauseStep == 2 && !paused) {
                        pauseStep = 3;
                        System.out.println("FIXTURE resumed");
                    }
                }
            }
            if (!started && client.screen instanceof TitleScreen && client.getOverlay() == null) {
                started = true;
                if (REMOTE) {
                    client.setScreen(new ConnectScreen(client.screen, client, "127.0.0.1", 25587));
                    return;
                }
                if (new File(client.gameDirectory, "saves/" + WORLD).exists())
                    throw new IllegalStateException("Expected a new disposable world");
                RegistryAccess.RegistryHolder registries = RegistryAccess.builtin();
                WorldGenSettings defaults = WorldGenSettings.demoSettings(registries);
                FlatLevelSource flat =
                        new FlatLevelSource(
                                FlatLevelGeneratorSettings.getDefault(
                                        registries.registryOrThrow(Registry.BIOME_REGISTRY)));
                client.createLevel(
                        WORLD,
                        new LevelSettings(
                                WORLD,
                                GameType.CREATIVE,
                                false,
                                Difficulty.PEACEFUL,
                                true,
                                new GameRules(),
                                DataPackConfig.DEFAULT),
                        registries,
                        new WorldGenSettings(
                                defaults.seed(),
                                false,
                                false,
                                WorldGenSettings.withOverworld(
                                        registries.registryOrThrow(
                                                Registry.DIMENSION_TYPE_REGISTRY),
                                        defaults.dimensions(),
                                        flat)));
            }
            if (done) {
                if (client.getSingleplayerServer() != null)
                    client.getSingleplayerServer().halt(false);
                if (client.level != null) client.level.disconnect();
                client.clearLevel();
                client.stop();
                return;
            }
            if (MINIMAL) return;
            if (client.screen instanceof MonitorScreen) {
                if (monitorTicks == 15 && !((MonitorScreen) client.screen).press(110, 8))
                    throw new AssertionError("Resolved tab unavailable");
                if (monitorTicks == 35 && !((MonitorScreen) client.screen).press(15, 42))
                    throw new AssertionError("Cannot locate resolved fault");
                if (++monitorTicks == 1) System.out.println("FIXTURE monitor open");
                if (monitorTicks == 65) {
                    client.player.closeContainer();
                    if (REMOTE) guide = true;
                }
            }
            if (guide && client.player != null && client.level != null) {
                if (settingsTicks == 0 && client.screen == null) {
                    client.setScreen(new com.ctux.backport.core.SettingsScreen());
                    System.out.println("FIXTURE settings open");
                    settingsTicks++;
                    return;
                }
                if (client.screen instanceof com.ctux.backport.core.SettingsScreen settings) {
                    if (!settings.serverReady()) {
                        if (++waitingForSnapshot > 200)
                            throw new AssertionError(
                                    "Settings snapshot did not arrive within ten seconds");
                        return;
                    }
                    if (++settingsTicks > 180)
                        throw new AssertionError("Settings save acknowledgement timeout");
                    var frame =
                            com.ctux.ae2craftingtime.core.UiPrimitives.SettingsLayout.fit(
                                    client.screen.width, client.screen.height, 0, 0);
                    if (settingsTicks == 45) {
                        System.out.println(
                                "FIXTURE settings response ticks="
                                        + waitingForSnapshot
                                        + " editable="
                                        + settings.serverEditable());
                        if (settings.serverEditable() == REMOTE)
                            throw new AssertionError(
                                    "Unexpected server permission for "
                                            + (REMOTE ? "non-op" : "world owner"));
                        client.screen.mouseClicked(frame.frame() + 108, frame.top() + 8, 0);
                        System.out.println("FIXTURE server settings");
                    }
                    if (settingsTicks == 89 && !REMOTE) {
                        var registry = com.ctux.ae2craftingtime.core.CoreSettingsValues.REGISTRY;
                        var scope =
                                com.ctux.ae2craftingtime.core.SplitSettingsRegistry.Scope.SERVER;
                        var groups = registry.categories(Settings.owners(), scope);
                        var entry =
                                registry.visible(Settings.owners(), scope).stream()
                                        .filter(e -> e.key().equals("craftingSuspension"))
                                        .findFirst()
                                        .get();
                        int index = groups.indexOf(entry.category());
                        var rows =
                                registry.visible(Settings.owners(), scope).stream()
                                        .filter(e -> e.category().equals(entry.category()))
                                        .toList();
                        client.screen.mouseClicked(
                                frame.groups().x() + 4, frame.groups().rowY(0, index) + 6, 0);
                        client.screen.mouseClicked(
                                frame.rows().x() + 4,
                                frame.rows().rowY(0, rows.indexOf(entry)) + 6,
                                0);
                    }
                    if (settingsTicks == 90)
                        client.screen.mouseClicked(
                                frame.frame() + frame.width() - 45, frame.footer() + 8, 0);
                    return;
                }
                if (bookTicks == 0 && client.screen == null) {
                    if (!REMOTE && Settings.enabled(OptionFeature.CRAFTING_SUSPENSION))
                        throw new AssertionError("Settings update did not reach server");
                    ItemStack book = item("ae2craftingguide:guide");
                    book.getItem().use(client.level, client.player, InteractionHand.MAIN_HAND);
                    if (!(client.screen instanceof BookViewScreen))
                        throw new AssertionError("Guide did not open");
                    if (!planOrder || !statusOrder)
                        throw new AssertionError("Sort controls missing");
                    BookViewScreen screen = (BookViewScreen) client.screen;
                    if (!screen.setPage(1) || !screen.setPage(0))
                        throw new AssertionError("Guide navigation failed");
                    System.out.println("FIXTURE guide open");
                    bookTicks = 1;
                } else if (bookTicks > 0 && ++bookTicks == 80) {
                    client.setScreen(null);
                    guide = false;
                    if (REMOTE) {
                        if (pauseStep != 3)
                            throw new AssertionError("No suspension acknowledgement");
                        System.out.println("FIXTURE PASS client");
                        done = true;
                    }
                }
            }
        }
    }

    static void server(MinecraftServer server) {
        if (REMOTE
                && (server == null
                        || !server.isDedicatedServer()
                        || !"127.0.0.1".equals(server.getLocalIp())
                        || server.getPort() != 25587)) return;
        if (REMOTE && Boolean.getBoolean("ae2ct.verifyRestart")) {
            if (done || !WORLD.equals(server.getWorldData().getLevelName())) return;
            NetworkHistory history = NetworkHistory.of(server.overworld());
            if (history.profiler.snapshotSamples().isEmpty()
                    || history.recipes.snapshotSamples().isEmpty())
                throw new AssertionError("Missing persisted crafting history");
            boolean guideInstalled =
                    Registry.ITEM.get(new ResourceLocation("ae2craftingguide:guide")) != Items.AIR;
            boolean monitorInstalled =
                    Registry.ITEM.get(new ResourceLocation("ae2issuesmonitor:monitor"))
                            != Items.AIR;
            if (server.getRecipeManager()
                                    .byKey(new ResourceLocation("ae2craftingguide:guide"))
                                    .isPresent()
                            != guideInstalled
                    || server.getRecipeManager()
                                    .byKey(new ResourceLocation("ae2issuesmonitor:monitor"))
                                    .isPresent()
                            != (guideInstalled && monitorInstalled))
                throw new AssertionError("Incorrect recipe availability");
            System.out.println(
                    "FIXTURE PASS restart guide="
                            + guideInstalled
                            + " monitor="
                            + monitorInstalled);
            done = true;
            return;
        }
        if ((!REMOTE && !started)
                || done
                || server == null
                || !WORLD.equals(server.getWorldData().getLevelName())
                || server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        if (!player.isCreative()) throw new AssertionError("Expected creative mode");
        try {
            run(server.overworld(), player);
        } catch (Exception e) {
            throw new IllegalStateException("Fixture tick " + ticks, e);
        }
    }

    static ItemStack item(String id) {
        ItemStack result = new ItemStack(Registry.ITEM.get(new ResourceLocation(id)));
        if (result.isEmpty()) throw new AssertionError(id);
        return result;
    }

    static void block(ServerLevel level, BlockPos pos, String name) {
        if (!level.setBlockAndUpdate(
                pos, Registry.BLOCK.get(new ResourceLocation(name)).defaultBlockState()))
            throw new AssertionError("Cannot place " + name);
    }

    private static void run(ServerLevel level, ServerPlayer player) throws Exception {
        ++ticks;
        if (ticks == 40) {
            Settings.server().features().setEnabled(OptionFeature.CRAFTING_SUSPENSION, true);
            if (!MINIMAL)
                for (String recipe :
                        new String[] {"ae2craftingguide:guide", "ae2issuesmonitor:monitor"}) {
                    if (!level.getRecipeManager().byKey(new ResourceLocation(recipe)).isPresent())
                        throw new AssertionError("Missing recipe " + recipe);
                }
            base = player.blockPosition().offset(0, 1, 3);
            block(level, base, "appliedenergistics2:interface");
            block(level, base.above(), "appliedenergistics2:creative_energy_cell");
            block(
                    level,
                    base.east(),
                    SAWMILL
                            ? "mekanism:precision_sawmill"
                            : "appliedenergistics2:molecular_assembler");
            block(level, base.above().west(), "appliedenergistics2:chest");
            block(level, base.south(), "appliedenergistics2:1k_crafting_storage");
            if (TWO_CPUS) block(level, base.west(), "appliedenergistics2:1k_crafting_storage");
            if (!MINIMAL) block(level, base.north(), "ae2issuesmonitor:monitor");
            var terminal = base.above().above();
            block(level, terminal, "appliedenergistics2:cable_bus");
            var bus = (appeng.api.parts.IPartHost) level.getBlockEntity(terminal);
            if (bus.addPart(
                                    item("appliedenergistics2:fluix_glass_cable"),
                                    AEPartLocation.INTERNAL,
                                    player,
                                    InteractionHand.MAIN_HAND)
                            == null
                    || bus.addPart(
                                    item("appliedenergistics2:terminal"),
                                    AEPartLocation.NORTH,
                                    player,
                                    InteractionHand.MAIN_HAND)
                            == null) throw new AssertionError("Cannot attach ME terminal");
            if (Boolean.getBoolean("ae2ct.optional"))
                FixtureMod.optional(level, base.above().south(), player, false);
            System.out.println("FIXTURE network placed " + base);
        }
        if (ticks == 65) {
            InterfaceTileEntity provider = (InterfaceTileEntity) level.getBlockEntity(base);
            ChestTileEntity chest = (ChestTileEntity) level.getBlockEntity(base.above().west());
            ItemStack pattern = item("appliedenergistics2:encoded_pattern");
            ItemStack[] in = new ItemStack[9];
            Arrays.fill(in, ItemStack.EMPTY);
            in[0] = new ItemStack(Items.OAK_LOG);
            EncodedPatternItem.encodeCraftingPattern(
                    pattern,
                    in,
                    new ItemStack[] {new ItemStack(Items.OAK_PLANKS, 4)},
                    new ResourceLocation("minecraft:oak_planks"),
                    false);
            if (SAWMILL) {
                Settings.server()
                        .features()
                        .setEnabled(OptionFeature.CHANCE_OUTPUT_DETECTION, true);
                FixtureMod.orient(level, base.east());
                provider.setSide(Direction.WEST);
                if (!provider.getTargets().equals(java.util.EnumSet.of(Direction.EAST)))
                    throw new AssertionError("Sawmill orientation");
                pattern = item("appliedenergistics2:encoded_pattern");
                EncodedPatternItem.encodeProcessingPattern(
                        pattern,
                        in,
                        new ItemStack[] {
                            new ItemStack(Items.OAK_PLANKS, 6),
                            item("mekanism:sawdust"),
                            ItemStack.EMPTY
                        });
            }
            FixtureMod.fill(chest, provider, item("appliedenergistics2:1k_storage_cell"), pattern);
            for (int i = 1; i <= 2; i++) {
                var loop = item("appliedenergistics2:encoded_pattern");
                in[0] = new ItemStack(i == 1 ? Items.DIAMOND : Items.EMERALD);
                EncodedPatternItem.encodeProcessingPattern(
                        loop,
                        in,
                        new ItemStack[] {
                            new ItemStack(i == 1 ? Items.EMERALD : Items.DIAMOND),
                            ItemStack.EMPTY,
                            ItemStack.EMPTY
                        });
                FixtureMod.setPattern(provider, i, loop);
            }
            source = new PlayerSource(player, provider);
            grid = provider.getGridNode(AEPartLocation.INTERNAL).getGrid();
            System.out.println("FIXTURE pattern installed");
        }
        if (ticks < 120) return;
        if (ticks > 2000) throw new AssertionError("Timed out waiting for crafting");
        ICraftingGrid crafting = grid.getCache(ICraftingGrid.class);
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        IItemStorageChannel channel =
                Api.instance().storage().getStorageChannel(IItemStorageChannel.class);
        IAEItemStack output = AEItemStack.fromItemStack(new ItemStack(Items.OAK_PLANKS, 64));
        if (SAWMILL) {
            var dust = item("mekanism:sawdust");
            if (ticks == 120) {
                storage.getInventory(channel)
                        .injectItems(
                                AEItemStack.fromItemStack(new ItemStack(Items.OAK_LOG)),
                                Actionable.MODULATE,
                                source);
                plan =
                        crafting.beginCraftingJob(
                                level,
                                grid,
                                source,
                                AEItemStack.fromItemStack(new ItemStack(Items.OAK_PLANKS, 6)),
                                null);
            } else if (link == null && plan.isDone()) {
                if (plan.get().isSimulation()) throw new AssertionError("Sawmill simulation");
                link = crafting.submitJob(plan.get(), null, null, false, source);
                if (link == null
                        || !ContainerOpener.openContainer(
                                CraftingCPUContainer.TYPE,
                                player,
                                ContainerLocator.forTileEntity(level.getBlockEntity(base.south()))))
                    throw new AssertionError("No sawmill status");
                System.out.println("FIXTURE sawmill status");
            } else if (ticks == 240) {
                var timing = Timing.capture(player);
                if (timing == null
                        || timing.chance(dust.getItem()) != 2500
                        || timing.chance(Items.OAK_PLANKS) != 0)
                    throw new AssertionError(
                            "Unexpected sawdust chance "
                                    + (timing == null ? -1 : timing.chance(dust.getItem())));
                System.out.println("FIXTURE PASS sawdust 25% guaranteed planks excluded");
                link.cancel();
                done = true;
            }
            return;
        }
        if (ticks == 120) {
            if (Boolean.getBoolean("ae2ct.optional"))
                FixtureMod.optional(level, base.above().south(), player, true);
            System.out.println("FIXTURE CPUs " + crafting.getCpus().size());
            IAEItemStack logs =
                    AEItemStack.fromItemStack(new ItemStack(Items.OAK_LOG, TWO_CPUS ? 56 : 48));
            if (storage.getInventory(channel).injectItems(logs, Actionable.MODULATE, source)
                    != null) throw new AssertionError("Logs rejected");
        }
        if (completed == 3 && CHECK_CLICKS && resetAt >= 0) {
            if (plan == null) {
                plan = crafting.beginCraftingJob(level, grid, source, output, null);
            } else if (plan.isDone() && resetAt == 0) {
                if (!ContainerOpener.openContainer(
                        CraftConfirmContainer.TYPE,
                        player,
                        ContainerLocator.forTileEntity(level.getBlockEntity(base.above().west()))))
                    throw new AssertionError("Reset plan unavailable");
                CraftConfirmContainer confirm = (CraftConfirmContainer) player.containerMenu;
                confirm.setItemToCreate(output);
                confirm.setJob(plan);
                resetAt = ticks;
                System.out.println("FIXTURE reset plan");
            } else if (resetAt > 0) {
                var history = NetworkHistory.of(grid);
                var key = NetworkHistory.key(grid, output);
                if (!history.recipes.stats(key).isPresent()) {
                    if (history.profiler.stats(key).isPresent()
                            || history.accuracy.stats(key).isPresent())
                        throw new AssertionError("Reset left stale history");
                    System.out.println("FIXTURE reset confirmed");
                    resetAt = -1;
                    player.closeContainer();
                    guide = true;
                } else if (ticks - resetAt > 400) throw new AssertionError("Click reset timed out");
            }
            return;
        }
        if (completed == 3) {
            if (!CHECK_CLICKS && terminalTicks < 100) {
                if (terminalTicks++ == 0) {
                    if (!ContainerOpener.openContainer(
                            appeng.container.me.items.ItemTerminalContainer.TYPE,
                            player,
                            ContainerLocator.forTileEntitySide(
                                    level.getBlockEntity(base.above().above()), Direction.NORTH)))
                        throw new AssertionError("Cannot open terminal");
                    System.out.println("FIXTURE item terminal");
                }
                if (terminalTicks == 100) {
                    if (!REMOTE && !terminalVerified)
                        throw new AssertionError("Missing terminal estimate");
                    player.closeContainer();
                    var tagged = new ItemStack(Items.OAK_LOG);
                    tagged.getOrCreateTag().putBoolean("fixture", true);
                    if (storage.getInventory(channel)
                                    .injectItems(
                                            AEItemStack.fromItemStack(tagged),
                                            Actionable.MODULATE,
                                            source)
                            != null) throw new AssertionError("Variant injection");
                    plan = crafting.beginCraftingJob(level, grid, source, output, null);
                }
                return;
            }
            if (!CHECK_CLICKS && variantTicks < 100) {
                if (!plan.isDone()) return;
                if (variantTicks++ == 0) {
                    if (!plan.get().isSimulation()
                            || !ContainerOpener.openContainer(
                                    CraftConfirmContainer.TYPE,
                                    player,
                                    ContainerLocator.forTileEntity(
                                            level.getBlockEntity(base.above().west()))))
                        throw new AssertionError("Missing variant simulation");
                    var confirm = (CraftConfirmContainer) player.containerMenu;
                    confirm.setItemToCreate(output);
                    confirm.setJob(plan);
                    System.out.println("FIXTURE variant plan");
                }
                if (variantTicks == 50 || variantTicks == 100) {
                    var confirm = (CraftConfirmContainer) player.containerMenu;
                    var entries = confirm.getPlan().getEntries();
                    var timing = Timing.capture(player);
                    var missing =
                            entries.stream()
                                    .filter(
                                            e ->
                                                    e.getItem().getItem() == Items.OAK_LOG
                                                            && e.getMissingAmount() > 0)
                                    .findFirst()
                                    .orElseThrow();
                    if (timing == null
                            || timing.recurrent(entries.indexOf(missing))
                            || timing.variant(entries.indexOf(missing)) != (variantTicks == 50))
                        throw new AssertionError("Incorrect stored variant");
                    if (variantTicks == 50) {
                        storage.getInventory(channel)
                                .injectItems(
                                        AEItemStack.fromItemStack(new ItemStack(Items.OAK_LOG)),
                                        Actionable.MODULATE,
                                        source);
                    } else {
                        System.out.println("FIXTURE exact match suppressed variant");
                        player.closeContainer();
                        Settings.server()
                                .features()
                                .setEnabled(OptionFeature.RECURRENT_DETECTION, true);
                        plan =
                                crafting.beginCraftingJob(
                                        level,
                                        grid,
                                        source,
                                        AEItemStack.fromItemStack(new ItemStack(Items.DIAMOND)),
                                        null);
                    }
                }
                return;
            }
            if (!CHECK_CLICKS && loopTicks < 70) {
                if (!plan.isDone()) return;
                if (loopTicks++ == 0) {
                    if (!plan.get().isSimulation()
                            || !ContainerOpener.openContainer(
                                    CraftConfirmContainer.TYPE,
                                    player,
                                    ContainerLocator.forTileEntity(
                                            level.getBlockEntity(base.above().west()))))
                        throw new AssertionError("Missing loop simulation");
                    var confirm = (CraftConfirmContainer) player.containerMenu;
                    confirm.setItemToCreate(plan.get().getOutput());
                    confirm.setJob(plan);
                    System.out.println("FIXTURE loop plan");
                }
                if (loopTicks == 70) {
                    var entries =
                            ((CraftConfirmContainer) player.containerMenu).getPlan().getEntries();
                    var timing = Timing.capture(player);
                    if (timing == null
                            || entries.stream()
                                    .noneMatch(
                                            e ->
                                                    e.getMissingAmount() > 0
                                                            && timing.recurrent(
                                                                    entries.indexOf(e))))
                        throw new AssertionError("Loop not detected");
                    System.out.println("FIXTURE recurrent ingredient");
                    player.closeContainer();
                }
                return;
            }
            if (!CHECK_CLICKS && storageTicks < 125) {
                var chest = (ChestTileEntity) level.getBlockEntity(base.above().west());
                var cpu =
                        ((appeng.tile.crafting.CraftingTileEntity)
                                        level.getBlockEntity(base.south()))
                                .getCluster();
                if (++storageTicks == 1) FixtureMod.cell(chest, ItemStack.EMPTY);
                if (storageTicks == 20) {
                    cpu.addStorage(AEItemStack.fromItemStack(new ItemStack(Items.COBBLESTONE)));
                    if (!ContainerOpener.openContainer(
                            CraftingCPUContainer.TYPE,
                            player,
                            ContainerLocator.forTileEntity(level.getBlockEntity(base.south()))))
                        throw new AssertionError("Storage status unavailable");
                }
                if (storageTicks == 35 || storageTicks == 125) {
                    var timing = Timing.capture(player);
                    if (timing == null || timing.noSpace != (storageTicks == 35))
                        throw new AssertionError("Incorrect rejected return at " + storageTicks);
                    if (storageTicks == 35) System.out.println("FIXTURE no space");
                    else {
                        var stored =
                                storage.getInventory(channel)
                                        .getStorageList()
                                        .findPrecise(
                                                AEItemStack.fromItemStack(
                                                        new ItemStack(Items.COBBLESTONE)));
                        if (stored == null || stored.getStackSize() != 1)
                            throw new AssertionError("CPU did not return item");
                        System.out.println("FIXTURE storage recovered");
                        player.closeContainer();
                        guide = true;
                    }
                }
                if (storageTicks == 85)
                    FixtureMod.cell(chest, item("appliedenergistics2:1k_storage_cell"));
                return;
            }
            if (REMOTE || !guide && bookTicks >= 80) {
                if (!opened) {
                    opened = true;
                    BlockPos pos = base.north();
                    level.getBlockState(pos)
                            .use(
                                    level,
                                    player,
                                    InteractionHand.MAIN_HAND,
                                    new BlockHitResult(
                                            Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
                } else if (REMOTE
                        ? player.containerMenu == player.inventoryMenu
                        : monitorTicks >= 65) {
                    System.out.println("FIXTURE PASS");
                    done = true;
                }
            }
            return;
        }
        if (TWO_CPUS && link != null && completed == 2 && !switched) {
            if (parallel == null) {
                var other = AEItemStack.fromItemStack(new ItemStack(Items.OAK_PLANKS, 32));
                parallel = crafting.beginCraftingJob(level, grid, source, other, null);
            } else if (parallel.isDone() && !secondStarted) {
                var extra = parallel.get();
                if (extra.isSimulation()
                        || crafting.submitJob(extra, null, null, false, source) == null)
                    throw new AssertionError("Parallel job rejected");
                secondStarted = true;
            }
            if (secondStarted
                    && player.containerMenu
                            instanceof com.ctux.backport.time.mixin.StatusAccess status
                    && status.ctuxCpu() != null) {
                var id = ((JobView) (Object) status.ctuxCpu()).ctuxJobId();
                // The cycler can reorder its entries when the second CPU becomes busy.
                if (selecting < 27) {
                    firstJob = id;
                    if (selecting == 25) System.out.println("FIXTURE selected before click " + id);
                } else if (firstJob == null)
                    throw new AssertionError("No selected CPU before sort");
                else if (!id.equals(firstJob)
                        && crafting.getCpus().stream().filter(ICraftingCPU::isBusy).count() == 2
                        && selecting >= 27) {
                    switched = true;
                    System.out.println("FIXTURE changed busy CPU " + id);
                }
            }
        }
        if (link != null && completed == 1 && recovered && !dispatched) {
            for (ICraftingCPU cpu : crafting.getCpus()) {
                if (cpu.isBusy() && !((JobView) cpu).ctuxWaiting(output)) {
                    dispatched = true;
                    System.out.println("FIXTURE first dispatch");
                }
            }
        }
        if (link != null && completed == 1 && !recovered && serverPaused >= 20) {
            IssueHistory history =
                    NetworkHistory.of(grid).incidents.history(NetworkHistory.network(grid));
            if (!history.snapshot().isEmpty()) {
                if (!history.snapshot().get(0).active())
                    throw new AssertionError("Missing active incident");
                if (history.snapshot().get(0).detail().positions().isEmpty())
                    throw new AssertionError("Missing provider");
                if (locating == 0) {
                    if (crafting.getCpus().stream()
                            .noneMatch(cpu -> cpu.isBusy() && ((JobView) cpu).ctuxWaiting(output)))
                        throw new AssertionError("Missing waiting output");
                    var id = history.snapshot().get(0).id();
                    var commands = player.getServer().getCommands();
                    var sourceStack = player.createCommandSourceStack();
                    if (commands.performCommand(
                                    sourceStack,
                                    "ae2craftingtime locate " + java.util.UUID.randomUUID())
                            != 0) throw new AssertionError("Accepted unknown provider record");
                    String command = "ae2craftingtime locate " + id;
                    if (commands.performCommand(sourceStack, command) != 1
                            || commands.performCommand(sourceStack, command) != 0)
                        throw new AssertionError("Provider locate or cooldown failed");
                    System.out.println("FIXTURE provider located");
                    locating = ticks;
                    return;
                }
                if (ticks - locating == 45) {
                    player.closeContainer();
                    player.teleportTo(
                            level, base.getX() + 3.5, base.getY() - 1, base.getZ() - 2.5, 45, 0);
                    System.out.println("FIXTURE provider view");
                }
                if (ticks - locating < 95) return;
                System.out.println("FIXTURE delayed " + history.snapshot().get(0).fault().reason());
                block(level, base.east(), "appliedenergistics2:molecular_assembler");
                recovered = true;
            } else if (ticks - stalledAt > 460) throw new AssertionError("No delay recorded");
        }
        if (link != null && completed == 1) {
            for (ICraftingCPU cpu : crafting.getCpus()) {
                if (!cpu.isBusy() || !((JobView) cpu).ctuxSuspended()) continue;
                long remaining = ((CraftingCPUCluster) cpu).getRemainingItemCount();
                if (++serverPaused == 25) pausedRemaining = remaining;
                if (serverPaused > 25 && remaining != pausedRemaining)
                    throw new AssertionError("Dispatched while suspended");
            }
        }
        if (plan == null) {
            plan = crafting.beginCraftingJob(level, grid, source, output, null);
        } else if (link == null && plan.isDone()) {
            ICraftingJob job = plan.get();
            if (job.isSimulation()) throw new AssertionError("Simulation only");
            if (completed == 0) {
                ICraftingCPU cpu = crafting.getCpus().iterator().next();
                var probe = AEItemStack.fromItemStack(new ItemStack(Items.OAK_LOG));
                var key = NetworkHistory.key(grid, probe);
                var recipes = NetworkHistory.of(grid).recipes;
                ExternalCpuProfiling.startJob(cpu, grid, job, source, ticks - 10);
                ExternalCpuProfiling.expectOutput(cpu, grid, probe, 1, ticks - 10);
                if (!recipes.hasPending(key)) throw new AssertionError("External CPU not tracked");
                ExternalCpuProfiling.setSuspended(cpu, true, ticks - 8);
                if (!recipes.isSuspended(cpu))
                    throw new AssertionError("External CPU not suspended");
                ExternalCpuProfiling.setSuspended(cpu, false, ticks - 6);
                ExternalCpuProfiling.acceptOutput(cpu, grid, probe, 1, ticks);
                ExternalCpuProfiling.finishJob(cpu, false, ticks);
                if (recipes.hasPending(key)
                        || !recipes.clearSamples(key)
                        || ExternalCpuProfiling.remainingMillis(cpu).isPresent())
                    throw new AssertionError("External CPU sample or cleanup missing");
                System.out.println("FIXTURE external CPU API");
            }
            if (completed == 1) {
                if (confirmAt == 0) {
                    if (!ContainerOpener.openContainer(
                            CraftConfirmContainer.TYPE,
                            player,
                            ContainerLocator.forTileEntity(
                                    level.getBlockEntity(base.above().west()))))
                        throw new AssertionError("Plan did not open");
                    CraftConfirmContainer confirm = (CraftConfirmContainer) player.containerMenu;
                    confirm.setItemToCreate(output);
                    confirm.setJob(plan);
                    confirmAt = ticks;
                    System.out.println("FIXTURE plan open");
                    return;
                }
                if (ticks - confirmAt < 100) return;
                Timing timing = Timing.capture(player);
                if (timing == null
                        || timing.seconds <= 0
                        || !timing.rates.containsKey(Items.OAK_PLANKS))
                    throw new AssertionError("Missing plan total or recipe");
                player.closeContainer();
            }
            if (completed == 1) {
                level.removeBlock(base.east(), false);
                stalledAt = ticks;
            }
            var primary =
                    ((appeng.tile.crafting.CraftingTileEntity) level.getBlockEntity(base.south()))
                            .getCluster();
            link = crafting.submitJob(job, null, TWO_CPUS ? primary : null, false, source);
            if (link == null) throw new AssertionError("No CPU accepted job");
            if (completed == 2) {
                var selected =
                        (JobView)
                                crafting.getCpus().stream()
                                        .filter(ICraftingCPU::isBusy)
                                        .findFirst()
                                        .get();
                var graph = selected.ctuxPrediction();
                if (graph == null
                        || com.ctux.backport.core.JobPrediction.remaining(
                                        graph, NetworkHistory.of(grid))
                                .isEmpty()) throw new AssertionError("Missing dependency estimate");
                CompoundTag snapshot = new CompoundTag();
                ((CraftingCPUCluster) (Object) selected).writeToNBT(snapshot);
                var saved =
                        com.ctux.ae2craftingtime.core.CraftingJobEstimateCodec.decode(
                                        snapshot.getByteArray("ctuxGraph"))
                                .orElseThrow(() -> new AssertionError("Missing saved graph"));
                if (!saved.jobId().equals(selected.ctuxJobId()))
                    throw new AssertionError("Saved graph identity mismatch");
            }
            if (completed == 2) {
                if (!ContainerOpener.openContainer(
                        appeng.container.me.crafting.CraftingStatusContainer.TYPE,
                        player,
                        ContainerLocator.forTileEntity(level.getBlockEntity(base.above().west()))))
                    throw new AssertionError("Terminal status did not open");
                System.out.println("FIXTURE terminal status");
            } else if (!ContainerOpener.openContainer(
                    CraftingCPUContainer.TYPE,
                    player,
                    ContainerLocator.forTileEntity(level.getBlockEntity(base.south()))))
                throw new AssertionError("Status did not open");
            System.out.println("FIXTURE job submitted");
        } else if (link != null && crafting.getCpus().stream().noneMatch(c -> c.isBusy())) {
            NetworkHistory data = NetworkHistory.of(grid);
            player.closeContainer();
            long estimate = data.profiler.remainingSeconds(NetworkHistory.key(grid, output), 64, 0);
            if (estimate < 0) throw new AssertionError("No learned estimate");
            System.out.println(
                    "FIXTURE completed "
                            + (++completed)
                            + " estimate="
                            + estimate
                            + " recipes="
                            + data.recipes.snapshotSamples().size());
            link = null;
            plan = null;
            if (MINIMAL) {
                var stored = storage.getInventory(channel).getStorageList().findPrecise(output);
                if (stored == null
                        || stored.getStackSize() != 64
                        || data.recipes.snapshotSamples().isEmpty())
                    throw new AssertionError("Missing minimal craft");
                System.out.println("FIXTURE PASS minimal craft");
                done = true;
                return;
            }
            if (completed == 2) {
                if (!recovered
                        || data.incidents
                                .history(NetworkHistory.network(grid))
                                .snapshot()
                                .get(0)
                                .active()) throw new AssertionError("Incident did not resolve");
                if (REMOTE ? serverPaused < 20 : pauseStep != 3)
                    throw new AssertionError("Suspension round trip missing");
                IAEItemStack stored =
                        storage.getInventory(channel).getStorageList().findPrecise(output);
                if (stored == null || stored.getStackSize() != 128)
                    throw new AssertionError("Expected 128 planks");
                if (data.accuracy.stats(NetworkHistory.key(grid, output)).isPresent())
                    throw new AssertionError("Suspended job recorded as accuracy sample");
            }
            if (completed == 3) {
                if (!dispatched) throw new AssertionError("Waiting did not clear");
                var stats =
                        data.accuracy
                                .stats(NetworkHistory.key(grid, output))
                                .orElseThrow(
                                        () -> new AssertionError("Missing prediction accuracy"));
                if (TWO_CPUS && !switched)
                    throw new AssertionError("Sorted CPU selection did not change");
                if (stats.sampleCount() != (TWO_CPUS ? 2 : 1)
                        || stats.lastActualTickSeconds() <= 0
                        || stats.lastPredictedSeconds() <= 0)
                    throw new AssertionError("Incorrect accuracy history");
                var stored = storage.getInventory(channel).getStorageList().findPrecise(output);
                if (stored == null || stored.getStackSize() != (TWO_CPUS ? 224 : 192))
                    throw new AssertionError("Incorrect final plank count");
                var report =
                        new net.minecraft.CrashReport(
                                "Fixture diagnostics", new IllegalStateException("fixture"));
                String details = report.getFriendlyReport();
                if (!details.contains("AE2 Crafting Debug SERVER")
                        || !details.contains("job finished"))
                    throw new AssertionError("Missing crafting crash context");
                System.out.println("FIXTURE crash context");
                System.out.println(
                        "FIXTURE accuracy predicted="
                                + stats.lastPredictedSeconds()
                                + " actual="
                                + stats.lastActualTickSeconds());
            }
        }
    }
}
