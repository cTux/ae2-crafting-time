package com.ctux.backport.time;

import appeng.util.ReadableNumberConverter;
import com.ctux.ae2craftingtime.core.ClientConfig;
import com.ctux.ae2craftingtime.core.ClientConfig.Color;
import com.ctux.ae2craftingtime.core.CraftingRowState;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ThroughputNumbers;
import com.ctux.ae2craftingtime.core.TimeClientSettings;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TtcColor;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.core.TtcSort;
import com.ctux.backport.core.Settings;
import com.ctux.backport.time.mixin.PlanAccess;
import com.ctux.backport.time.mixin.StatusAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class TimeDisplay {
    private static ClientConfig config = TimeClientSettings.read(Settings.client());
    private static int order;
    private static int cpuOrder;

    public static boolean cpuSortable() {
        return visible()
                && current.selectedJob != null
                && config.features().enabled(OptionFeature.CPU_SORT_CONTROL);
    }

    public static Component cpuLabel() {
        return new TextComponent(cpuOrder == 0 ? "CPU: AE2" : cpuOrder == 1 ? "CPU ↑" : "CPU ↓");
    }

    public static void cycleCpuOrder() {
        cpuOrder = (cpuOrder + 1) % 3;
    }

    public static String cpuTotal() {
        if (!visible()
                || suspended()
                || current.remaining == null
                || !config.features().enabled(OptionFeature.CPU_CARD_TOTAL)) return null;
        return TimeEstimate.format(current.remaining);
    }

    public static boolean chooseCpu(boolean reverse) {
        if (!cpuSortable() || cpuOrder == 0) return false;
        TimeMod.send(new CpuCycle(menu.containerId, current.selectedJob, cpuOrder == 2, reverse));
        return true;
    }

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

    private static double fastest, slowest;

    public static <T> List<T> sorted(
            List<T> entries, boolean plan, Function<T, ItemStack> item, ToLongFunction<T> amount) {
        if (!visible() || suspended()) return entries;
        fastest = Double.POSITIVE_INFINITY;
        slowest = 0;
        if (config.features().enabled(OptionFeature.TTC_COLORS)) {
            for (var entry : entries) {
                Double rate = current.rates.get(item.apply(entry).getItem());
                long count = amount.applyAsLong(entry);
                if (rate == null || count <= 0) continue;
                double ms = count * 1000.0 / rate;
                fastest = Math.min(fastest, ms);
                slowest = Math.max(slowest, ms);
            }
        }
        if (!sortable(plan) || order(plan) == 0) return entries;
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
                            : Optional.of(
                                    new TtcEstimate(
                                            count * 1000.0 / rate,
                                            current.reliable.contains(item.apply(e).getItem())));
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

    public static void compact(
            List<Component> lines, long stored, long crafting, long scheduled, boolean plan) {
        if (!visible()
                || suspended()
                || !enabled(OptionFeature.PLAN_ROWS, OptionFeature.STATUS_ROWS)
                || (!plan && !config.features().enabled(OptionFeature.COMPACT_STATUS_AMOUNTS)))
            return;
        var converter = ReadableNumberConverter.INSTANCE;
        String a = converter.toWideReadableForm(stored);
        String c = converter.toWideReadableForm(crafting);
        String text =
                plan
                        ? CraftingRowState.compactPlanAmounts(stored, a, crafting, c)
                        : CraftingRowState.compactAmounts(
                                stored,
                                a,
                                crafting,
                                c,
                                scheduled,
                                converter.toWideReadableForm(scheduled));
        if (text.isEmpty()) return;
        lines.clear();
        lines.add(new TextComponent(text));
    }

    private static java.util.UUID lastClick;
    private static long lastClickAt;

    private static boolean warning(ItemStack stack) {
        if (current.incident == null || current.blocked != stack.getItem()) return false;
        OptionFeature feature =
                switch (current.reason) {
                    case "NO_PROVIDER" -> OptionFeature.NO_PROVIDER_STATUS;
                    case "NO_POWER" -> OptionFeature.NO_POWER_STATUS;
                    case "NO_SPACE" -> OptionFeature.NO_SPACE_STATUS;
                    case "NO_CHANNEL" -> OptionFeature.NO_CHANNEL_STATUS;
                    case "NO_TARGET" -> OptionFeature.NO_TARGET_STATUS;
                    case "INPUT_BLOCKED" -> OptionFeature.INPUT_BLOCKED_STATUS;
                    default -> OptionFeature.DELAYED_STATUS;
                };
        return config.features().enabled(feature);
    }

    public static void hover(ItemStack stack, long amount, List<Component> tooltip) {
        if (!visible() || amount <= 0 || suspended()) return;
        if (current.chance(stack.getItem()) > 0
                && config.features().enabled(OptionFeature.CHANCE_OUTPUT_STATUS)) {
            String percent =
                    java.math.BigDecimal.valueOf(current.chance(stack.getItem()), 2)
                                    .stripTrailingZeros()
                                    .toPlainString()
                            + "%";
            tooltip.add(new TranslatableComponent("ae2craftingtime.chance.detail", percent));
            tooltip.add(new TranslatableComponent("ae2craftingtime.chance.action"));
        }
        if (warning(stack) && config.features().enabled(OptionFeature.PROVIDER_LOCATE_CLICK)) {
            hover = stack;
            if (config.features().enabled(OptionFeature.CONTROL_HINTS))
                tooltip.add(new TranslatableComponent("ae2craftingtime.issue.locate"));
        }
        if (!current.rates.containsKey(stack.getItem())) return;
        hover = stack;
        if (config.features().enabled(OptionFeature.DETAILED_TOOLTIPS))
            tooltip.add(
                    new TranslatableComponent(
                            "ae2craftingtime.rate",
                            ThroughputNumbers.hover(
                                    current.rates.get(stack.getItem()),
                                    config.features()
                                            .enabled(OptionFeature.COMPACT_HOVER_NUMBERS))));
        var sample = current.accuracy.get(stack.getItem());
        if (sample != null && config.features().enabled(OptionFeature.ACCURACY_DETAILS))
            tooltip.add(
                    new TranslatableComponent(
                            "ae2craftingtime.accuracy",
                            TimeEstimate.formatDuration(sample.predicted() * 1000.0),
                            TimeEstimate.formatDuration(sample.actual() * 1000.0)));
        if (config.features().enabled(OptionFeature.CONTROL_HINTS))
            tooltip.add(new TranslatableComponent("ae2craftingtime.controls"));
    }

    public static boolean click(double x, double y, int button) {
        if (!visible()
                || hover == null
                || button != 0
                || Math.abs(x - mouseX) > 2
                || Math.abs(y - mouseY) > 2) return false;
        if (!net.minecraft.client.gui.screens.Screen.hasControlDown()) {
            if (!warning(hover) || !config.features().enabled(OptionFeature.PROVIDER_LOCATE_CLICK))
                return false;
            long now = System.nanoTime();
            if (current.incident.equals(lastClick) && now - lastClickAt < 350_000_000L) {
                TimeMod.send(RowAction.locate(menu.containerId, hover.getItem(), current.incident));
                lastClick = null;
                return true;
            }
            lastClick = current.incident;
            lastClickAt = now;
            return false;
        }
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
        ProviderMarkers.accept(notice);
        if (player == null
                || !notice.chat
                || !config.features().enabled(OptionFeature.RECEIVE_CRAFT_WARNINGS)) return;
        var item = Registry.ITEM.get(notice.item);
        var message =
                new TranslatableComponent(
                        "ae2craftingtime.delay", new ItemStack(item).getHoverName());
        if (!notice.positions.isEmpty()
                && config.features().enabled(OptionFeature.PROVIDER_LOCATE_CLICK))
            message.withStyle(
                    style ->
                            style.withUnderlined(true)
                                    .withClickEvent(
                                            new net.minecraft.network.chat.ClickEvent(
                                                    net.minecraft.network.chat.ClickEvent.Action
                                                            .RUN_COMMAND,
                                                    "/ae2craftingtime locate " + notice.id)));
        player.displayClientMessage(message, false);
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
        if (menu != player.containerMenu
                || current == null
                || !java.util.Objects.equals(update.correlation, current.correlation)) {
            String screen =
                    player.containerMenu instanceof PlanAccess
                            ? "ae2craftingtime:plan"
                            : player.containerMenu instanceof StatusAccess
                                    ? "ae2craftingtime:status"
                                    : "ae2craftingtime:terminal";
            DebugHub.emit(
                    DebugEvent.Side.CLIENT,
                    () ->
                            DebugEvent.of(
                                    DebugEvent.Side.CLIENT,
                                    DebugEvent.Module.TIME,
                                    DebugEvent.Kind.DISPLAY,
                                    update.correlation,
                                    screen,
                                    DebugEvent.Outcome.OBSERVED));
        }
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
        String token = current.correlation;
        DebugHub.emit(
                DebugEvent.Side.CLIENT,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.CLIENT,
                                DebugEvent.Module.TIME,
                                DebugEvent.Kind.CONTROL,
                                token,
                                "ae2craftingtime:suspension",
                                DebugEvent.Outcome.OBSERVED));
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
                && System.nanoTime() - received
                        < (menu instanceof appeng.container.me.common.MEMonitorableContainer<?>
                                ? 6_000_000_000L
                                : 2_000_000_000L);
    }

    public static void storage(
            List<Component> lines,
            appeng.container.me.crafting.CraftingStatusEntry entry,
            boolean tooltip) {
        if (!visible()
                || !current.noSpace
                || !config.features().enabled(OptionFeature.NO_SPACE_STATUS)
                || entry.getStoredAmount() <= 0
                || entry.getActiveAmount() > 0
                || entry.getPendingAmount() > 0) return;
        if (tooltip) {
            lines.add(new TranslatableComponent("ae2craftingtime.space.detail"));
            lines.add(new TranslatableComponent("ae2craftingtime.space.action"));
        } else
            lines.add(
                    new TranslatableComponent("ae2craftingtime.issue.NO_SPACE")
                            .withStyle(net.minecraft.ChatFormatting.RED));
    }

    public static void total(PoseStack pose) {
        if (menu instanceof StatusAccess && current != null && current.selectedJob == null) return;
        if (!visible() || !enabled(OptionFeature.PLAN_TOTAL, OptionFeature.STATUS_TOTAL)) return;
        var font = Minecraft.getInstance().font;
        Component label =
                suspended()
                        ? new TranslatableComponent("gui.ae2craftingtime.suspended")
                        : current.remaining != null
                                ? new TranslatableComponent(
                                        "ae2craftingtime.duration",
                                        TimeEstimate.format(current.remaining))
                                : current.seconds < 0
                                        ? new TranslatableComponent("ae2craftingtime.learning")
                                        : new TranslatableComponent(
                                                "ae2craftingtime.seconds", current.seconds);
        if (config.badgeBackground())
            GuiComponent.fill(
                    pose,
                    6,
                    -12,
                    10 + font.width(label),
                    0,
                    (config.badgeOpacity() << 24) | config.color(Color.BADGE));
        int color =
                config.color(
                        current.remaining == null && current.seconds < 0
                                ? Color.COLLECTING
                                : Color.TOTAL);
        if (config.features().enabled(OptionFeature.TEXT_SHADOW))
            font.drawShadow(pose, label, 8, -10, color);
        else font.draw(pose, label, 8, -10, color);
    }

    public static void variant(
            List<Component> lines,
            appeng.container.me.crafting.CraftingPlanSummaryEntry row,
            boolean tooltip) {
        if (row.getMissingAmount() <= 0
                || !visible()
                || !(menu instanceof appeng.container.me.crafting.CraftConfirmContainer confirm)
                || confirm.getPlan() == null) return;
        int index = confirm.getPlan().getEntries().indexOf(row);
        if (index < 0) return;
        if (current.recurrent(index) && config.features().enabled(OptionFeature.RECURRENT_STATUS)) {
            int pos = lines.size() - (row.getCraftAmount() > 0 ? 2 : 1);
            if (pos >= 0) {
                String amount =
                        tooltip
                                ? Long.toString(row.getMissingAmount())
                                : ReadableNumberConverter.INSTANCE.toWideReadableForm(
                                        row.getMissingAmount());
                lines.set(
                        pos,
                        new TranslatableComponent("ae2craftingtime.recurrent", amount)
                                .withStyle(net.minecraft.ChatFormatting.RED));
                if (tooltip)
                    lines.add(new TranslatableComponent("ae2craftingtime.recurrent.detail"));
            }
        }
        if (!current.variant(index)) return;
        if (tooltip) {
            lines.add(new TranslatableComponent("ae2craftingtime.variant.detail"));
            lines.add(new TranslatableComponent("ae2craftingtime.variant.action"));
        } else lines.add(new TranslatableComponent("ae2craftingtime.variant"));
    }

    public static void row(List<Component> lines, ItemStack stack, long amount) {
        if (!visible()
                || !enabled(OptionFeature.PLAN_ROWS, OptionFeature.STATUS_ROWS)
                || suspended()
                || amount <= 0) return;
        if (current.chance(stack.getItem()) > 0
                && config.features().enabled(OptionFeature.CHANCE_OUTPUT_STATUS)
                && (!warning(stack) || "DELAYED".equals(current.reason))) {
            lines.add(
                    new TranslatableComponent("ae2craftingtime.chance")
                            .withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        if (warning(stack)) {
            lines.add(
                    new TranslatableComponent("ae2craftingtime.issue." + current.reason)
                            .withStyle(
                                    style ->
                                            style.withColor(
                                                    TextColor.fromRgb(
                                                            config.color(Color.DELAYED)))));
            return;
        }
        if (current.waiting.contains(stack.getItem())
                && config.features().enabled(OptionFeature.WAITING_STATUS)) {
            lines.add(new TranslatableComponent("ae2craftingtime.waiting"));
            return;
        }
        Double rate = current.rates.get(stack.getItem());
        if (rate == null) {
            if (!config.features().enabled(OptionFeature.COLLECTING_STATUS)) return;
            lines.add(
                    new TranslatableComponent("ae2craftingtime.learning")
                            .withStyle(
                                    style ->
                                            style.withColor(
                                                    TextColor.fromRgb(
                                                            config.color(Color.COLLECTING)))));
            return;
        }
        TtcEstimate estimate =
                new TtcEstimate(amount * 1000.0 / rate, current.reliable.contains(stack.getItem()));
        var label =
                estimate.instant() && config.features().enabled(OptionFeature.INSTANT_STATUS)
                        ? new TranslatableComponent("ae2craftingtime.instant")
                        : new TranslatableComponent(
                                "ae2craftingtime.duration", TimeEstimate.format(estimate));
        if (!(menu instanceof appeng.container.me.common.MEMonitorableContainer<?>)
                && config.features().enabled(OptionFeature.TTC_COLORS)
                && slowest > 0) {
            int rgb =
                    TtcColor.forMilliseconds(
                            estimate.durationMs(),
                            fastest,
                            slowest,
                            config.color(Color.FAST),
                            config.color(Color.MIDDLE),
                            config.color(Color.SLOW));
            label.withStyle(style -> style.withColor(TextColor.fromRgb(rgb)));
        }
        lines.add(label);
    }
}
