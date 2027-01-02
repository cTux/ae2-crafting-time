package com.ctux.backport.time;

import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class TimeDisplay {
    private static final com.ctux.ae2craftingtime.core.ClientConfig config =
            com.ctux.ae2craftingtime.core.TimeClientSettings.read(
                    com.ctux.backport.core.Settings.client());

    public static boolean sortable(boolean plan) {
        return visible()
                && config.features()
                        .enabled(
                                plan
                                        ? com.ctux.ae2craftingtime.core.OptionFeature
                                                .PLAN_SORT_CONTROL
                                        : com.ctux.ae2craftingtime.core.OptionFeature
                                                .STATUS_SORT_CONTROL);
    }

    public static int order(boolean plan) {
        return plan ? config.planSort() : config.statusSort();
    }

    public static Component sortLabel(boolean plan) {
        int order = order(plan);
        return new TextComponent(order == 0 ? "AE2" : order == 1 ? "TTC ↑" : "TTC ↓");
    }

    public static void cycle(boolean plan) {
        int next = (order(plan) + 1) % 3;
        if (plan) config.setPlanSort(next);
        else config.setStatusSort(next);
        try {
            com.ctux.backport.core.Settings.saveClient(
                    com.ctux.ae2craftingtime.core.TimeClientSettings.write(config));
        } catch (java.io.IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("ae2craftingtime")
                    .warn("Cannot save crafting sort", ex);
        }
    }

    public static <T> List<T> sorted(
            List<T> entries,
            boolean plan,
            java.util.function.Function<T, ItemStack> item,
            java.util.function.ToLongFunction<T> amount) {
        if (!sortable(plan) || order(plan) == 0 || suspended()) return entries;
        return com.ctux.ae2craftingtime.core.TtcSort.copySorted(
                entries,
                e -> {
                    Double rate = current.rates.get(item.apply(e).getItem());
                    long count = amount.applyAsLong(e);
                    return rate == null || count <= 0
                            ? java.util.Optional.empty()
                            : java.util.Optional.of(new TtcEstimate(count * 1000.0 / rate, true));
                },
                (a, b) -> 0,
                order(plan) == 2);
    }

    private static boolean enabled(
            com.ctux.ae2craftingtime.core.OptionFeature plan,
            com.ctux.ae2craftingtime.core.OptionFeature status) {
        return config.features()
                .enabled(menu instanceof com.ctux.backport.time.mixin.PlanAccess ? plan : status);
    }

    private static AbstractContainerMenu menu;
    private static Timing current;
    private static long received;

    private TimeDisplay() {}

    public static void accept(Timing update) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu.containerId != update.window) return;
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
                new com.ctux.ae2craftingtime.core.CraftingSuspension.Request(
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
        if (!visible()
                || !enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.PLAN_TOTAL,
                        com.ctux.ae2craftingtime.core.OptionFeature.STATUS_TOTAL)) return;
        var font = Minecraft.getInstance().font;
        Component label =
                suspended()
                        ? new TranslatableComponent("gui.ae2craftingtime.suspended")
                        : current.seconds < 0
                                ? new TranslatableComponent("ae2craftingtime.learning")
                                : new TranslatableComponent(
                                        "ae2craftingtime.seconds", current.seconds);
        if (config.features().enabled(com.ctux.ae2craftingtime.core.OptionFeature.TEXT_SHADOW))
            font.drawShadow(pose, label, 8, -10, 0xffffff);
        else font.draw(pose, label, 8, -10, 0xffffff);
    }

    public static void row(List<Component> lines, ItemStack stack, long amount) {
        if (!visible()
                || !enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.PLAN_ROWS,
                        com.ctux.ae2craftingtime.core.OptionFeature.STATUS_ROWS)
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
