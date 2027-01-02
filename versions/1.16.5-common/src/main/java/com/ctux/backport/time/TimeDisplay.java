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
        if (!visible()) return;
        var font = Minecraft.getInstance().font;
        Component label =
                suspended()
                        ? new TranslatableComponent("gui.ae2craftingtime.suspended")
                        : current.seconds < 0
                                ? new TranslatableComponent("ae2craftingtime.learning")
                                : new TranslatableComponent(
                                        "ae2craftingtime.seconds", current.seconds);
        font.drawShadow(pose, label, 8, -10, 0xffffff);
    }

    public static void row(List<Component> lines, ItemStack stack, long amount) {
        if (!visible() || suspended() || amount <= 0) return;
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
