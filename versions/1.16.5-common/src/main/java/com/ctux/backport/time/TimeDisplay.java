package com.ctux.backport.time;

import com.ctux.ae2craftingtime.core.ClientConfig;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.TimeClientSettings;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.core.TtcSort;
import com.ctux.backport.core.Settings;
import com.ctux.backport.time.mixin.PlanAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class TimeDisplay {
    private static ClientConfig config = TimeClientSettings.read(Settings.client());
    private static int order;
    private static int configVersion = Settings.clientVersion();

    private static void refresh() {
        if (configVersion != Settings.clientVersion()) {
            config = TimeClientSettings.read(Settings.client());
            configVersion = Settings.clientVersion();
        }
    }

    public static boolean sortable(boolean plan) {
        return visible()
                && config.features()
                        .enabled(
                                plan
                                        ? OptionFeature.PLAN_SORT_CONTROL
                                        : OptionFeature.STATUS_SORT_CONTROL);
    }

    public static int order(boolean plan) {
        return order;
    }

    public static Component sortLabel(boolean plan) {
        int order = order(plan);
        return new TextComponent(order == 0 ? "AE2" : order == 1 ? "TTC ↑" : "TTC ↓");
    }

    public static void cycle(boolean plan) {
        order = (order + 1) % 3;
    }

    public static <T> List<T> sorted(
            List<T> entries, boolean plan, Function<T, ItemStack> item, ToLongFunction<T> amount) {
        if (!sortable(plan) || order(plan) == 0 || suspended()) return entries;
        return TtcSort.copyPrioritizedSorted(
                entries,
                e ->
                        e instanceof appeng.container.me.crafting.CraftingPlanSummaryEntry summary
                                && summary.getMissingAmount() > 0,
                e -> {
                    Double rate = current.rates.get(item.apply(e).getItem());
                    long count = amount.applyAsLong(e);
                    return rate == null || count <= 0
                            ? Optional.empty()
                            : Optional.of(new TtcEstimate(count * 1000.0 / rate, true));
                },
                (a, b) -> 0,
                true,
                order(plan) == 2);
    }

    private static boolean enabled(OptionFeature plan, OptionFeature status) {
        return config.features().enabled(menu instanceof PlanAccess ? plan : status);
    }

    private static ItemStack hover;
    private static double mouseX, mouseY;

    public static void beginRows() {
        hover = null;
        var mc = Minecraft.getInstance();
        mouseX =
                mc.mouseHandler.xpos()
                        * mc.getWindow().getGuiScaledWidth()
                        / mc.getWindow().getScreenWidth();
        mouseY =
                mc.mouseHandler.ypos()
                        * mc.getWindow().getGuiScaledHeight()
                        / mc.getWindow().getScreenHeight();
    }

    public static void hover(ItemStack stack, long amount, List<Component> tooltip) {
        if (!visible() || amount <= 0 || suspended() || !current.rates.containsKey(stack.getItem()))
            return;
        hover = stack;
        if (config.features().enabled(OptionFeature.CONTROL_HINTS))
            tooltip.add(new TranslatableComponent("ae2craftingtime.controls"));
    }

    public static boolean click(double x, double y, int button) {
        if (!visible()
                || hover == null
                || button != 0
                || !net.minecraft.client.gui.screens.Screen.hasControlDown()
                || Math.abs(x - mouseX) > 2
                || Math.abs(y - mouseY) > 2) return false;
        boolean reset = net.minecraft.client.gui.screens.Screen.hasAltDown();
        if (!config.features()
                .enabled(
                        reset
                                ? OptionFeature.RESET_HISTORY_CLICK
                                : OptionFeature.TTC_DETAILS_CLICK)) return false;
        TimeMod.send(new RowAction(menu.containerId, hover.getItem(), reset));
        return true;
    }

    private static AbstractContainerMenu menu;
    private static Timing current;
    private static long received;

    private TimeDisplay() {}

    static void delayed(DelayNotice notice) {
        refresh();
        var player = Minecraft.getInstance().player;
        if (player == null || !config.features().enabled(OptionFeature.RECEIVE_CRAFT_WARNINGS))
            return;
        var item = Registry.ITEM.get(notice.item);
        player.displayClientMessage(
                new TranslatableComponent(
                        "ae2craftingtime.delay", new ItemStack(item).getHoverName()),
                false);
    }

    public static void accept(Timing update) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu.containerId != update.window) return;
        refresh();
        if (menu != player.containerMenu)
            order =
                    player.containerMenu instanceof PlanAccess
                            ? config.planSort()
                            : config.statusSort();
        menu = player.containerMenu;
        current = update;
        received = System.nanoTime();
    }

    public static boolean canSuspend() {
        return visible()
                && current.state != null
                && current.state.hasJob()
                && current.state.enabled();
    }

    public static boolean suspended() {
        return canSuspend() && current.state.suspended();
    }

    public static void toggle() {
        if (!canSuspend()) return;
        var state = current.state;
        TimeMod.send(
                new CraftingSuspension.Request(
                        state.containerId(),
                        state.cpuContext(),
                        state.jobId(),
                        !state.suspended()));
    }

    private static boolean visible() {
        var player = Minecraft.getInstance().player;
        return player != null
                && current != null
                && player.containerMenu == menu
                && System.nanoTime() - received < 2_000_000_000L;
    }

    public static void total(PoseStack pose) {
        if (!visible() || !enabled(OptionFeature.PLAN_TOTAL, OptionFeature.STATUS_TOTAL)) return;
        var font = Minecraft.getInstance().font;
        Component label =
                suspended()
                        ? new TranslatableComponent("gui.ae2craftingtime.suspended")
                        : current.seconds < 0
                                ? new TranslatableComponent("ae2craftingtime.learning")
                                : new TranslatableComponent(
                                        "ae2craftingtime.seconds", current.seconds);
        if (config.features().enabled(OptionFeature.TEXT_SHADOW))
            font.drawShadow(pose, label, 8, -10, 0xffffff);
        else font.draw(pose, label, 8, -10, 0xffffff);
    }

    public static void row(List<Component> lines, ItemStack stack, long amount) {
        if (!visible()
                || !enabled(OptionFeature.PLAN_ROWS, OptionFeature.STATUS_ROWS)
                || suspended()
                || amount <= 0) return;
        Double rate = current.rates.get(stack.getItem());
        lines.add(
                rate == null
                        ? new TranslatableComponent("ae2craftingtime.learning")
                        : new TextComponent(
                                "TTC: "
                                        + TimeEstimate.format(
                                                new TtcEstimate(amount * 1000.0 / rate, true))));
    }
}
