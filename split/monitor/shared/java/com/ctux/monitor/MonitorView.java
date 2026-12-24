package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.UiPrimitives;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class MonitorView {
    static final int WIDTH = MonitorLayout.WIDTH, HEIGHT = MonitorLayout.HEIGHT;
    private static final int BLUE = 0xff63ddff, WHITE = 0xfff4faff, MUTED = 0xffafbbca;
    interface Canvas extends UiPrimitives.Canvas {
        void text(String value, int x, int y, int color, int max);
        void icon(ItemStack item, int x, int y);
        default void dimIcon(int x, int y) {
            box(x, y, 16, 16, 0x850c1017);
        }
    }

    public static int hit(MonitorMenu menu, int x, int y) {
        return MonitorLayout.hit(menu.data.get(0), menu.data.get(1), menu.data.get(3), x, y, menu::located);
    }

    static ItemStack hoveredIcon(MonitorMenu menu, int x, int y) {
        if (x < 12 || x >= 28) return ItemStack.EMPTY;
        for (int row = 0; row < menu.data.get(3); row++) {
            int top = 35 + row * 18;
            if (y < top || y >= top + 16) continue;
            int off = 4 + row * MonitorMenu.STRIDE;
            var item = BuiltInRegistries.ITEM.byId((menu.data.get(off) & 65535) |
                    menu.data.get(off + 1) << 16);
            return new ItemStack(item == null || item == Items.AIR ? Items.PAPER : item);
        }
        return ItemStack.EMPTY;
    }

    private static String tr(String key) { return Component.translatable("monitor." + key).getString(); }

    static void draw(Canvas c, MonitorMenu menu, int x, int y) {
        var data = menu.data;
        int action = hit(menu, x, y);
        int offset = data.get(0), total = data.get(1), filter = data.get(2);
        UiPrimitives.panel(c, 0, 17, WIDTH, HEIGHT - 17, BLUE, 0xff080b10);
        for (int i = 0; i < MonitorLayout.TABS.size(); i++) {
            int left = 10 + i * MonitorLayout.TAB_STRIDE;
            int id = MonitorLayout.TABS.get(i).ordinal();
            boolean current = filter == id;
            UiPrimitives.tab(c, left, 0, MonitorLayout.TAB_WIDTH, 17, current, action == 100 + id);
            String label = tr("label" + id);
            int width = net.minecraft.client.Minecraft.getInstance().font.width(label);
            c.text(label, left + Math.max(4, (MonitorLayout.TAB_WIDTH - width) / 2), 5,
                    current ? BLUE : WHITE, MonitorLayout.TAB_WIDTH - 8);
        }
        c.text(tr("tab" + filter), 11, 23, WHITE, 147);
        c.text("ME  /  " + total, WIDTH - 60, 23, BLUE, 57);
        if (total == 0) c.text(tr("empty"), 22, 118, MUTED, 210);
        var list = MonitorLayout.scroll(total);
        list.draw(c, offset);
        int shift = list.width() - list.contentWidth();
        for (int i = 0; i < data.get(3); i++) {
            int off = 4 + i * MonitorMenu.STRIDE, top = 35 + i * 18;
            boolean selected = action == offset + i;
            boolean located = menu.located(i);
            int muted = located ? MUTED : 0xff747f8d;
            UiPrimitives.row(c, 10, top, WIDTH - 20 - shift, 17,
                    selected ? 0xff164255 : located ? 0xff181d24 : 0xff10151c,
                    selected, BLUE, MonitorLayout.ROW_INSET - 10);
            var item = BuiltInRegistries.ITEM.byId((data.get(off) & 65535) | data.get(off + 1) << 16);
            var stack = new ItemStack(item == null ? Items.AIR : item);
            c.icon(stack.isEmpty() ? new ItemStack(Items.PAPER) : stack, 12, top);
            if (!located) c.dimIcon(12, top);
            c.text(stack.isEmpty() ? tr("resource") : stack.getHoverName().getString(), 31, top + 5, located ? WHITE : 0xff8994a3, 128 - shift);
            int reason = data.get(off + 2) - 1;
            int flags = data.get(off + 3);
            if (reason >= 0 && reason < MonitorMenu.REASONS.length)
                c.text(tr(MonitorMenu.REASONS[reason]), 163 - shift, top + 5, located && (flags & 1) == 1 ? 0xffff8580 : muted, 77);
            long age = (data.get(off + 4) & 65535) | (long) (data.get(off + 5) & 65535) << 16;
            c.text(age < 60 ? age + "s" : age < 3600 ? age / 60 + "m" : age / 3600 + "h", 242 - shift, top + 5, muted, 27);
            MonitorIcons.marker(c, 274 - shift, top + 8, located);
        }
        if (data.get(MonitorMenu.UNAVAILABLE) != 0) c.text(tr("unavailable"), 38, 218, 0xffff8580, WIDTH - 76);
    }

    private final MonitorMenu menu;
    private int requested;
    private int grab = -1;

    MonitorView(MonitorMenu menu) { this.menu = menu; }

    boolean wheel(int x, int y, double delta) {
        var list = MonitorLayout.scroll(menu.data.get(1));
        if (!list.over(x, y) || list.max() == 0 || delta == 0) return false;
        scroll(list.wheel(list.clamp(requested), delta));
        return true;
    }

    boolean press(int x, int y) {
        var list = MonitorLayout.scroll(menu.data.get(1));
        requested = list.clamp(requested);
        int offset = menu.data.get(0);
        if (list.track(x, y)) {
            grab = list.grab(offset, y);
            if (y - grab != list.top(offset)) drag(y);
            return true;
        }
        int action = hit(menu, x, y);
        if (action < 0) return false;
        if (action >= 100) requested = 0;
        else if (offset != requested) return false;
        send(action);
        return true;
    }

    boolean drag(int y) {
        if (grab < 0) return false;
        scroll(MonitorLayout.scroll(menu.data.get(1)).drag(y - grab));
        return true;
    }

    boolean release() {
        boolean dragging = grab >= 0;
        grab = -1;
        return dragging;
    }

    private void scroll(int offset) {
        if (requested == offset) return;
        requested = offset;
        send(MonitorLayout.SCROLL + offset);
    }

    private void send(int action) {
        var client = net.minecraft.client.Minecraft.getInstance();
        client.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }
}
