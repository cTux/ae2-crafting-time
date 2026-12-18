package com.ctux.monitor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class MonitorView {
    static final int WIDTH = MonitorLayout.WIDTH, HEIGHT = MonitorLayout.HEIGHT;
    private static final int BLUE = 0xff63ddff, WHITE = 0xfff4faff, MUTED = 0xffafbbca;
    interface Canvas {
        void box(int x, int y, int w, int h, int color);
        void text(String value, int x, int y, int color, int max);
        void icon(ItemStack item, int x, int y);
    }

    public static int hit(MonitorMenu menu, int x, int y) {
        return MonitorLayout.hit(menu.data.get(0), menu.data.get(1), menu.data.get(3), x, y);
    }

    private static String tr(String key) { return Component.translatable("monitor." + key).getString(); }

    static void draw(Canvas c, MonitorMenu menu, int x, int y) {
        var data = menu.data;
        int action = hit(menu, x, y);
        int page = data.get(0), total = data.get(1), filter = data.get(2);
        for (int i = 0; i < 3; i++) {
            int left = 10 + i * 25;
            int color = filter == i || action == 100 + i ? BLUE : MUTED;
            c.box(left, 0, 23, 17, color);
            c.box(left + 1, 1, 21, 16, 0xff0b121a);
            if (i == 0) for (int j = 4; j <= 12; j += 4) {
                c.box(left + 5, j, 2, 2, color);
                c.box(left + 9, j, 9, 2, color);
            }
            else c.text(i == 1 ? "!" : "✔", left + (i == 1 ? 10 : 7), 5, color, 15);
        }
        c.box(0, 17, WIDTH, HEIGHT - 17, BLUE);
        c.box(1, 18, WIDTH - 2, HEIGHT - 19, 0xff080b10);
        c.text(tr("tab" + filter), 11, 23, WHITE, 147);
        c.text("ME  /  " + total, WIDTH - 60, 23, BLUE, 57);
        if (total == 0) c.text(tr("empty"), 22, 118, MUTED, 210);
        for (int i = 0; i < data.get(3); i++) {
            int off = 4 + i * MonitorMenu.STRIDE, top = 35 + i * 18;
            boolean selected = action == page * 10 + i;
            c.box(10, top, WIDTH - 20, 17, selected ? 0xff164255 : 0xff181d24);
            if (selected) {
                c.box(6, top, 2, 17, BLUE);
                c.box(WIDTH - 8, top, 2, 17, BLUE);
            }
            var item = BuiltInRegistries.ITEM.byId((data.get(off) & 65535) | data.get(off + 1) << 16);
            var stack = new ItemStack(item == null ? Items.AIR : item);
            c.icon(stack.isEmpty() ? new ItemStack(Items.PAPER) : stack, 12, top);
            c.text(stack.isEmpty() ? tr("resource") : stack.getHoverName().getString(), 31, top + 5, WHITE, 128);
            int reason = data.get(off + 2) - 1;
            int flags = data.get(off + 3);
            if (reason >= 0 && reason < MonitorMenu.REASONS.length)
                c.text(tr(MonitorMenu.REASONS[reason]), 163, top + 5, (flags & 1) == 1 ? 0xffff8580 : MUTED, 77);
            long age = (data.get(off + 4) & 65535) | (long) (data.get(off + 5) & 65535) << 16;
            c.text(age < 60 ? age + "s" : age < 3600 ? age / 60 + "m" : age / 3600 + "h", 242, top + 5, MUTED, 27);
            c.text((flags & 2) == 2 ? "+" : "i", 272, top + 5, BLUE, 9);
        }
        c.text("<", 13, 218, page > 0 ? BLUE : 0xff51545a, 10);
        if (data.get(MonitorMenu.UNAVAILABLE) != 0) c.text(tr("unavailable"), 38, 218, 0xffff8580, WIDTH - 76);
        else c.text((page + 1) + " / " + Math.max(1, (total + 9) / 10), 132, 218, WHITE, 48);
        c.text(">", WIDTH - 19, 218, total > (page + 1) * 10 ? BLUE : 0xff51545a, 10);
    }

    private MonitorView() {}
}
