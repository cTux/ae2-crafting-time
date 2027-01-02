package com.ctux.backport.core;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire.Action;
import com.ctux.ae2craftingtime.core.CoreSettingsWire.Message;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry.Entry;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry.Kind;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry.Scope;
import com.ctux.ae2craftingtime.core.UiPrimitives;
import com.ctux.ae2craftingtime.core.UiPrimitives.Scroll;
import com.ctux.ae2craftingtime.core.UiPrimitives.SettingsLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.TranslatableComponent;

public final class SettingsScreen extends Screen {
    private static final String PREFIX = "config.ae2craftingcore.";
    public static final KeyMapping KEY =
            new KeyMapping(PREFIX + "title", -1, "key.categories.misc");
    private static int sequence;
    private final Map<String, String> local = new LinkedHashMap<>(Settings.client());
    private final Map<String, String> remote = new LinkedHashMap<>();
    private Message snapshot;
    private int waiting;
    private Scope scope = Scope.CLIENT;
    private int group, firstGroup, firstRow, grab, pending, timeout;
    private String status = "";
    private List<String> groups;
    private List<Entry> entries;
    private SettingsLayout layout;
    private Scroll drag;

    public SettingsScreen() {
        super(new TranslatableComponent(PREFIX + "title"));
    }

    public boolean serverReady() {
        return snapshot != null;
    }

    public boolean serverEditable() {
        return snapshot != null && snapshot.editable();
    }

    public static void poll() {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick())
            if (mc.screen == null && mc.player != null) mc.setScreen(new SettingsScreen());
    }

    public static void accept(SettingsPacket packet) {
        if (!(Minecraft.getInstance().screen instanceof SettingsScreen screen)) return;
        var reply = packet.snapshot();
        if (screen.pending != 0 && reply.requestId() == screen.pending) {
            screen.onClose();
            return;
        }
        screen.status = screen.pending == 0 ? "" : "rejected_client_saved";
        screen.pending = 0;
        screen.snapshot = reply;
        screen.remote.clear();
        screen.remote.putAll(reply.values());
        screen.rebuild();
    }

    @Override
    protected void init() {
        rebuild();
        if (snapshot == null && minecraft.player != null)
            CoreMod.send(new SettingsPacket(new Message(Action.REQUEST, 0, false, 0, Map.of())));
    }

    @Override
    public void tick() {
        if (snapshot == null && minecraft.player != null && ++waiting % 40 == 0 && waiting <= 160)
            CoreMod.send(new SettingsPacket(new Message(Action.REQUEST, 0, false, 0, Map.of())));
        if (pending != 0 && ++timeout >= 120) {
            status = "timeout_client_saved";
            pending = 0;
            rebuild();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Map<String, String> values() {
        return scope == Scope.CLIENT ? local : remote;
    }

    private boolean editable() {
        return pending == 0 && (scope == Scope.CLIENT || snapshot != null && snapshot.editable());
    }

    private void rebuild() {
        buttons.clear();
        children.clear();
        setFocused(null);
        groups = CoreSettingsValues.REGISTRY.categories(Settings.owners(), scope);
        entries =
                CoreSettingsValues.REGISTRY.visible(Settings.owners(), scope).stream()
                        .filter(e -> e.category().equals(groups.get(group)))
                        .toList();
        layout = SettingsLayout.fit(width, height, groups.size(), entries.size());
        var rows = layout.rows();
        firstGroup = layout.groups().clamp(firstGroup);
        firstRow = rows.clamp(firstRow);
        for (int i = firstRow; i < rows.endExclusive(firstRow); i++) {
            var entry = entries.get(i);
            if (entry.kind() == Kind.BOOLEAN) continue;
            EditBox box =
                    new EditBox(
                            font,
                            rows.x() + rows.contentWidth() - 70,
                            rows.rowY(firstRow, i) + 2,
                            66,
                            16,
                            new TranslatableComponent(label(entry)));
            box.setMaxLength(32);
            box.setValue(values().getOrDefault(entry.id(), entry.defaultValue()));
            box.setEditable(editable());
            box.setResponder(value -> values().put(entry.id(), value));
            addButton(box);
        }
        int x = layout.frame() + 8, y = layout.footer();
        addButton(
                                new Button(
                                        x,
                                        y,
                                        100,
                                        20,
                                        new TranslatableComponent(PREFIX + "reset_group"),
                                        b -> {
                                            for (var entry : entries)
                                                values().put(entry.id(), entry.defaultValue());
                                            rebuild();
                                        }))
                        .active =
                editable();
        addButton(
                new Button(
                        x + layout.width() - 166,
                        y,
                        72,
                        20,
                        new TranslatableComponent("gui.cancel"),
                        b -> onClose()));
        addButton(
                                new Button(
                                        x + layout.width() - 88,
                                        y,
                                        72,
                                        20,
                                        new TranslatableComponent("gui.done"),
                                        b -> save()))
                        .active =
                pending == 0;
    }

    private void save() {
        try {
            for (Scope side : Scope.values()) {
                var source = side == Scope.CLIENT ? local : remote;
                for (var entry : CoreSettingsValues.REGISTRY.visible(Settings.owners(), side))
                    if (source.containsKey(entry.id())) entry.validate(source.get(entry.id()));
            }
            Settings.saveClient(local);
            if (snapshot != null && snapshot.editable() && !snapshot.values().equals(remote)) {
                pending = ++sequence;
                timeout = 0;
                status = "saving";
                CoreMod.send(
                        new SettingsPacket(
                                new Message(
                                        Action.UPDATE,
                                        snapshot.revision(),
                                        false,
                                        pending,
                                        remote)));
                rebuild();
            } else onClose();
        } catch (IllegalArgumentException invalid) {
            status = "invalid";
        } catch (IOException failure) {
            status = "save_failed";
        }
    }

    private String label(Entry entry) {
        String key = entry.key();
        if (entry.kind() == Kind.COLOR
                && key.endsWith("Color")
                && entry.owner().equals("ae2craftingtime"))
            key = "color." + key.substring(0, key.length() - 5);
        return PREFIX + key;
    }

    @Override
    public void render(PoseStack pose, int mx, int my, float partial) {
        fill(pose, 0, 0, width, height, UiPrimitives.WINDOW_OVERLAY);
        UiPrimitives.Canvas canvas = (x, y, w, h, color) -> fill(pose, x, y, x + w, y + h, color);
        int x = layout.frame(), top = layout.top();
        UiPrimitives.panel(
                canvas,
                x,
                top + 18,
                layout.width(),
                layout.footer() + 8 - top,
                0xff63ddff,
                0xff0b121a);
        for (int i = 0; i < 2; i++) {
            int left = x + 8 + i * 88;
            boolean selected = scope.ordinal() == i;
            UiPrimitives.tab(
                    canvas,
                    left,
                    top,
                    84,
                    18,
                    selected,
                    UiPrimitives.contains(mx, my, left, top, 84, 18));
            drawCenteredString(
                    pose,
                    font,
                    I18n.get(PREFIX + (i == 0 ? "client" : "server")),
                    left + 42,
                    top + 5,
                    selected ? 0x63ddff : 0xffffff);
        }
        var list = layout.groups();
        for (int i = firstGroup; i < list.endExclusive(firstGroup); i++) {
            String id = groups.get(i);
            String name = I18n.get(PREFIX + "group." + id.substring(id.indexOf(':') + 1));
            int y = list.rowY(firstGroup, i);
            UiPrimitives.row(
                    canvas,
                    list.x(),
                    y,
                    list.contentWidth(),
                    20,
                    i == group ? 0xff123345 : 0xff181d24,
                    false,
                    0,
                    0);
            font.draw(
                    pose,
                    font.plainSubstrByWidth(name, list.contentWidth() - 6),
                    list.x() + 3,
                    y + 6,
                    i == group ? 0x63ddff : 0xffffff);
        }
        list.draw(canvas, firstGroup);
        var rows = layout.rows();
        String hover = null;
        for (int i = firstRow; i < rows.endExclusive(firstRow); i++) {
            Entry entry = entries.get(i);
            int y = rows.rowY(firstRow, i);
            boolean over = UiPrimitives.contains(mx, my, rows.x(), y, rows.contentWidth(), 20);
            UiPrimitives.row(
                    canvas,
                    rows.x(),
                    y,
                    rows.contentWidth(),
                    20,
                    over ? 0xff223345 : 0xff181d24,
                    false,
                    0,
                    0);
            String name = I18n.get(label(entry));
            if (over) hover = name;
            font.draw(
                    pose,
                    font.plainSubstrByWidth(name, rows.contentWidth() - 78),
                    rows.x() + 4,
                    y + 6,
                    editable() ? 0xffffff : 0x929fac);
            if (entry.kind() == Kind.BOOLEAN) {
                boolean on =
                        Boolean.parseBoolean(
                                values().getOrDefault(entry.id(), entry.defaultValue()));
                String state = I18n.get(on ? "options.on" : "options.off");
                font.draw(
                        pose,
                        state,
                        rows.x() + rows.contentWidth() - font.width(state) - 5,
                        y + 6,
                        on ? 0x63ddff : 0xbac4d0);
            }
        }
        rows.draw(canvas, firstRow);
        String message = scope == Scope.SERVER && snapshot == null ? "server_loading" : status;
        if (!message.isEmpty())
            font.draw(pose, I18n.get(PREFIX + message), x + 9, layout.footer() - 14, 0xffcc90);
        super.render(pose, mx, my, partial);
        if (hover != null)
            renderTooltip(pose, new net.minecraft.network.chat.TextComponent(hover), mx, my);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        int mx = (int) x, my = (int) y;
        int tab = UiPrimitives.tabAt(mx, my, layout.frame() + 8, layout.top(), 88, 84, 2, 18);
        if (tab >= 0) {
            scope = Scope.values()[tab];
            group = firstGroup = firstRow = 0;
            rebuild();
            return true;
        }
        for (Scroll list : List.of(layout.groups(), layout.rows())) {
            if (list.track(mx, my)) {
                drag = list;
                grab = list.grab(list == layout.groups() ? firstGroup : firstRow, my);
                return mouseDragged(x, y, button, 0, 0);
            }
            if (!list.over(mx, my)) continue;
            int offset = (my - list.y()) / list.stride();
            if (list == layout.groups() && firstGroup + offset < groups.size()) {
                group = firstGroup + offset;
                firstRow = 0;
                rebuild();
                return true;
            }
            if (list == layout.rows() && editable() && firstRow + offset < entries.size()) {
                var entry = entries.get(firstRow + offset);
                if (entry.kind() == Kind.BOOLEAN) {
                    values().put(
                                    entry.id(),
                                    Boolean.toString(
                                            !Boolean.parseBoolean(
                                                    values().getOrDefault(
                                                                    entry.id(),
                                                                    entry.defaultValue()))));
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (drag == null) return super.mouseDragged(x, y, button, dx, dy);
        if (drag.x() == layout.groups().x()) firstGroup = drag.drag((int) y - grab);
        else firstRow = drag.drag((int) y - grab);
        rebuild();
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        drag = null;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (layout.groups().over((int) x, (int) y))
            firstGroup = layout.groups().wheel(firstGroup, delta);
        else if (layout.rows().over((int) x, (int) y))
            firstRow = layout.rows().wheel(firstRow, delta);
        else return false;
        rebuild();
        return true;
    }
}
