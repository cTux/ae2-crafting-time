package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.core.UiPrimitives;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Core-owned Configure surface; one draft survives Client/Server navigation. */
public final class CoreConfigureScreen extends ScrollingScreen {
    private static final int ROW_HEIGHT = 24;
    private static int nextRequestId = 1;
    private final Screen parent;
    private final Working working;
    private final SplitSettingsRegistry.Scope scope;
    private final String category;
    private UiPrimitives.Scroll groups, rows;
    private boolean draggingGroups, dragging;
    private int grab, footer, left, right;
    private String rowKey;
    private final String groupKey;
    private final Map<SplitSettingsRegistry.Entry, EditBox> inputs = new LinkedHashMap<>();
    private Button statusLine;
    private Button done;

    private static final class Working {
        final Map<String, Integer> offsets = new LinkedHashMap<>();
        final Map<SplitSettingsRegistry.Scope, String> selected = new LinkedHashMap<>();
        String status;
        boolean waiting;
        boolean refreshRequired;
        boolean refreshing;
        int waitTicks;
        int requestId;
        long refreshSequence;
        final Object connection = CoreClientSettings.connectionIdentity();
        final Map<String, String> client = new LinkedHashMap<>(CoreClientSettings.local());
        CoreSettingsWire.Message source = CoreClientSettings.snapshot();
        final Map<String, String> server = new LinkedHashMap<>(source == null ? Map.of() : source.values());
    }

    public CoreConfigureScreen(Screen parent) {
        this(parent, new Working(), SplitSettingsRegistry.Scope.CLIENT, null);
    }

    private CoreConfigureScreen(Screen parent, Working working, SplitSettingsRegistry.Scope scope,
            String category) {
        super(Component.translatable("config.ae2craftingcore.title"));
        this.parent = parent;
        this.working = working;
        this.scope = scope;
        if (category != null) working.selected.put(scope, category);
        this.category = working.selected.get(scope);
        this.groupKey = scope.name();
    }

    private static List<SplitSettingsRegistry.Entry> entries(SplitSettingsRegistry.Scope scope) {
        return CoreSettingsValues.REGISTRY.visible(scope == SplitSettingsRegistry.Scope.CLIENT
                ? CoreClientSettings.owners() : CoreClientSettings.serverOwners(), scope);
    }

    private List<String> categories() {
        return CoreSettingsValues.REGISTRY.categories(scope == SplitSettingsRegistry.Scope.CLIENT
                ? CoreClientSettings.owners() : CoreClientSettings.serverOwners(), scope);
    }

    private String currentCategory() {
        var groups = categories();
        return category != null && groups.contains(category) ? category : groups.isEmpty() ? null : groups.get(0);
    }

    @Override protected void init() {
        // Resize can hide rows. Retain valid edits even when the new viewport is shorter.
        var pending = new LinkedHashMap<String, String>();
        if (!inputs.isEmpty() && !commitInputs())
            inputs.forEach((entry, box) -> pending.put(entry.id(), box.getValue()));
        inputs.clear();
        statusLine = null;
        int panelWidth = Math.min(width - 8, 430);
        int frame = (width - panelWidth) / 2;
        left = frame + 8;
        right = frame + panelWidth - 8;
        int sidebar = Math.min(100, panelWidth / 4);
        int capacity = Math.min(8, Math.max(1, (height - 78) / ROW_HEIGHT));
        int top = (height - capacity * ROW_HEIGHT - 74) / 2;
        int start = top + 28;
        footer = start + capacity * ROW_HEIGHT + 17;
        var categories = categories();
        String selected = currentCategory();
        var visible = entries(scope).stream().filter(entry -> entry.category().equals(selected)).toList();
        rowKey = scope + "/" + selected;
        groups = new UiPrimitives.Scroll(left, start, sidebar, capacity, categories.size(), ROW_HEIGHT);
        rows = new UiPrimitives.Scroll(left + sidebar + 8, start, right - left - sidebar - 8,
                capacity, visible.size(), ROW_HEIGHT);
        int firstGroup = offset(groups);
        int firstRow = offset(rows);
        addRenderableOnly((graphics, mx, my, delta) -> {
            UiPrimitives.Canvas canvas = (x, y, w, h, color) -> graphics.fill(x, y, x + w, y + h, color);
            canvas.box(0, 0, width, height, UiPrimitives.WINDOW_OVERLAY);
            UiPrimitives.panel(canvas, frame, top + 19, panelWidth, footer + 29 - top - 19,
                    0xff63ddff, 0xff080b10);
            canvas.box(left, footer - 17, right - left, 1, 0xff475668);
            groups.draw(canvas, firstGroup);
            rows.draw(canvas, firstRow);
        });
        int tabX = left;
        for (var target : SplitSettingsRegistry.Scope.values()) {
            var tab = addRenderableWidget(new SettingsButton(tabX, top, 84, Component.translatable(
                    "config.ae2craftingcore." + target.name().toLowerCase(java.util.Locale.ROOT)),
                    button -> navigate(target, null), SettingsButton.Style.TAB, scope == target, null));
            tab.active = !working.waiting && scope != target;
            tabX += 88;
        }
        for (int index = firstGroup; index < Math.min(categories.size(), firstGroup + capacity); index++) {
            String group = categories.get(index);
            var name = Component.translatable("config." + (group.startsWith(SplitSettingsRegistry.TIME + ":")
                    ? SplitSettingsRegistry.CORE : group.substring(0, group.indexOf(':'))) + ".group."
                    + group.substring(group.indexOf(':') + 1));
            var tab = addRenderableWidget(new SettingsButton(left, start + (index - firstGroup) * ROW_HEIGHT,
                    groups.contentWidth(), name, button -> navigate(scope, group), SettingsButton.Style.BUTTON,
                    group.equals(selected), null));
            tab.active = !working.waiting && !group.equals(selected);
            if (font.width(name) > tab.getWidth() - 4) tab.setTooltip(Tooltip.create(name));
        }
        for (int index = firstRow; index < Math.min(visible.size(), firstRow + capacity); index++) {
            var entry = visible.get(index);
            int x = rows.x();
            int y = start + (index - firstRow) * ROW_HEIGHT;
            int rowWidth = rows.contentWidth();
            String value = workingValue(entry);
            if (entry.kind() == SplitSettingsRegistry.Kind.BOOLEAN) {
                boolean enabled = Boolean.parseBoolean(value);
                var button = addRenderableWidget(new SettingsButton(x, y, rowWidth, label(entry).copy().append(": ")
                        .append(Component.translatable(enabled ? "options.on" : "options.off")), pressed -> {
                            if (!commitInputs()) return;
                            values().put(entry.id(), Boolean.toString(!enabled));
                            rebuildWidgets();
                        }, SettingsButton.Style.ROW, enabled, label(entry)));
                button.active = editable();
                button.setTooltip(Tooltip.create(Component.translatable(
                        scope == SplitSettingsRegistry.Scope.CLIENT
                                ? "config.ae2craftingcore.client_help" : "config.ae2craftingcore.server_help",
                        label(entry), entry.defaultValue())));
            } else {
                var caption = addRenderableWidget(new SettingsButton(x, y, rowWidth - SettingsButton.VALUE_WIDTH - 2, label(entry),
                        ignored -> { }, SettingsButton.Style.CAPTION, false, label(entry)));
                caption.active = false;
                caption.setTooltip(Tooltip.create(label(entry)));
                var input = new EditBox(font, x + rowWidth - SettingsButton.VALUE_WIDTH + INPUT_OUTSET,
                        y + INPUT_OUTSET, SettingsButton.VALUE_WIDTH - 2 * INPUT_OUTSET,
                        20 - 2 * INPUT_OUTSET, label(entry));
                input.setMaxLength(32);
                input.setValue(pending.getOrDefault(entry.id(), value));
                input.setEditable(editable());
                input.setTooltip(Tooltip.create(entry.kind() == SplitSettingsRegistry.Kind.COLOR
                        ? Component.translatable("config.ae2craftingcore.color_help", entry.defaultValue())
                        : entry.key().equals("badgeOpacity")
                        ? Component.translatable("config.ae2craftingcore.opacity_help")
                        : entry.key().equals("planSort") || entry.key().equals("statusSort")
                        ? Component.translatable("config.ae2craftingcore.sort_help")
                        : Component.translatable("config.ae2craftingcore.range", entry.defaultValue(),
                                entry.minimum(), entry.maximum())));
                addRenderableWidget(input);
                inputs.put(entry, input);
            }
        }
        if (working.status != null) showStatus();
        else if (scope == SplitSettingsRegistry.Scope.SERVER && (working.source == null || !working.source.editable()))
            status(working.source == null ? "config.ae2craftingcore.unavailable" : "config.ae2craftingcore.read_only");
        int unit = (right - left - 12) / 4;
        var reset = action(left, unit + 10, "config.ae2craftingcore.reset_group", button -> {
            for (var entry : visible) values().put(entry.id(), entry.defaultValue());
            resetDraft(selected);
        });
        reset.active = editable();
        var resetAll = action(left + unit + 14, unit, "config.ae2craftingcore.reset_all", button -> {
            for (var entry : entries(SplitSettingsRegistry.Scope.CLIENT))
                working.client.put(entry.id(), entry.defaultValue());
            if (working.source != null && working.source.editable())
                for (var entry : entries(SplitSettingsRegistry.Scope.SERVER))
                    working.server.put(entry.id(), entry.defaultValue());
            resetDraft(selected);
        });
        resetAll.active = !working.waiting && !working.refreshRequired;
        action(right - 2 * unit + 6, unit - 5, "gui.cancel", button -> onClose());
        done = action(right - unit + 5, unit - 5, "gui.done", button -> save());
        if (working.refreshRequired) done.setMessage(Component.translatable("config.ae2craftingcore.refresh"));
        if (working.waiting) done.active = false;
    }

    private void resetDraft(String selected) {
        working.status = null;
        Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent, working, scope, selected));
    }

    private Component label(SplitSettingsRegistry.Entry entry) {
        if (entry.kind() == SplitSettingsRegistry.Kind.COLOR
                && entry.key().endsWith("Color")
                && entry.owner().equals(SplitSettingsRegistry.TIME))
            return Component.translatable("config.ae2craftingcore.color."
                    + entry.key().substring(0, entry.key().length() - "Color".length()));
        return Component.translatable("config." + (entry.owner().equals(SplitSettingsRegistry.TIME)
                ? SplitSettingsRegistry.CORE : entry.owner()) + "." + entry.key());
    }
    private Map<String, String> values() {
        return scope == SplitSettingsRegistry.Scope.CLIENT ? working.client : working.server;
    }
    private String workingValue(SplitSettingsRegistry.Entry entry) {
        return values().getOrDefault(entry.id(), entry.defaultValue());
    }
    private boolean editable() {
        return !working.waiting && !working.refreshRequired && (scope == SplitSettingsRegistry.Scope.CLIENT
                || working.source != null && working.source.editable());
    }
    private boolean commitInputs() {
        try {
            for (var item : inputs.entrySet()) values().put(item.getKey().id(),
                    item.getKey().validate(item.getValue().getValue()));
            if ("config.ae2craftingcore.invalid".equals(working.status)) {
                working.status = null;
                if (statusLine != null) statusLine.visible = false;
                if (done != null) done.setTooltip(null);
            }
            return true;
        } catch (IllegalArgumentException error) {
            working.status = "config.ae2craftingcore.invalid";
            showStatus();
            if (done != null) done.setTooltip(Tooltip.create(Component.translatable(working.status)));
            return false;
        }
    }
    private void navigate(SplitSettingsRegistry.Scope nextScope, String nextCategory) {
        if (working.waiting || !commitInputs()) return;
        Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent, working, nextScope,
                nextCategory));
    }
    private void save() {
        if (working.waiting) return;
        if (working.refreshRequired) {
            working.refreshSequence = CoreClientSettings.snapshotSequence();
            working.refreshing = true;
            working.waiting = true;
            working.waitTicks = 0;
            CoreClientSettings.request();
            rebuildWidgets();
            return;
        }
        if (working.waiting || !commitInputs()) return;
        boolean clientSaved = false;
        try {
            CoreClientSettings.saveLocal(working.client);
            clientSaved = true;
            if (working.source == null || working.server.equals(working.source.values())) {
                onClose();
                return;
            }
            var latest = CoreClientSettings.snapshot();
            if (working.connection != CoreClientSettings.connectionIdentity() || latest == null
                    || latest.revision() != working.source.revision() || !latest.editable()) {
                working.status = "config.ae2craftingcore.rejected_client_saved";
                working.refreshRequired = true;
                showStatus();
                done.setMessage(Component.translatable("config.ae2craftingcore.refresh"));
                done.setTooltip(Tooltip.create(Component.translatable(working.status)));
                return;
            }
            working.requestId = nextRequestId++;
            CoreClientSettings.update(working.source.revision(), working.requestId, working.server);
            working.waiting = true;
            working.waitTicks = 0;
            rebuildWidgets();
            done.active = false;
            done.setTooltip(Tooltip.create(Component.translatable("config.ae2craftingcore.saving")));
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            working.status = clientSaved ? "config.ae2craftingcore.rejected_client_saved"
                    : "config.ae2craftingcore.save_failed";
            working.refreshRequired = clientSaved;
            if (clientSaved) done.setMessage(Component.translatable("config.ae2craftingcore.refresh"));
            showStatus();
            done.setTooltip(Tooltip.create(Component.translatable(working.status)));
        }
    }
    @Override public void tick() {
        super.tick();
        if (working.connection != CoreClientSettings.connectionIdentity()) {
            Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent));
            return;
        }
        if (working.source == null && CoreClientSettings.snapshot() != null && !working.waiting) {
            commitInputs();
            working.source = CoreClientSettings.snapshot();
            working.server.clear();
            working.server.putAll(working.source.values());
            rebuildWidgets();
        }
        if (!working.waiting) return;
        var latest = CoreClientSettings.snapshot();
        if (working.refreshing && latest != null
                && CoreClientSettings.snapshotSequence() > working.refreshSequence) {
            Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent));
            return;
        }
        if (!working.refreshing && working.connection == CoreClientSettings.connectionIdentity()
                && latest != null && latest.requestId() == working.requestId) {
            working.waiting = false;
            working.refreshing = false;
            rebuildWidgets();
            done.active = true;
            if (latest.revision() > working.source.revision() && latest.values().equals(working.server)) {
                onClose();
            } else {
                working.status = "config.ae2craftingcore.rejected_client_saved";
                working.refreshRequired = true;
                showStatus();
                done.setMessage(Component.translatable("config.ae2craftingcore.refresh"));
                done.setTooltip(Tooltip.create(Component.translatable(working.status)));
            }
        } else if (++working.waitTicks > 200) {
            working.waiting = false;
            working.refreshing = false;
            rebuildWidgets();
            done.active = true;
            working.status = "config.ae2craftingcore.timeout_client_saved";
            working.refreshRequired = true;
            showStatus();
            done.setMessage(Component.translatable("config.ae2craftingcore.refresh"));
            done.setTooltip(Tooltip.create(Component.translatable(working.status)));
        }
    }
    @Override public void onClose() {
        if (!working.waiting) Minecraft.getInstance().setScreen(parent);
    }
    private Button action(int x, int w, String key, Button.OnPress press) {
        var name = Component.translatable(key);
        var button = addRenderableWidget(new SettingsButton(x, footer, w, name, press,
                SettingsButton.Style.BUTTON, false, null));
        if (font.width(name) > w - 4) button.setTooltip(Tooltip.create(name));
        return button;
    }

    private void showStatus() { status(working.status); }

    private void status(String key) {
        var message = Component.translatable(key);
        if (statusLine == null) {
            statusLine = addRenderableWidget(new SettingsButton(left, footer - 16, right - left, message,
                    ignored -> { }, SettingsButton.Style.STATUS, false, null));
            statusLine.active = false;
        } else statusLine.setMessage(message);
        statusLine.visible = true;
        statusLine.setTooltip(Tooltip.create(message));
    }

    private int offset(UiPrimitives.Scroll list) {
        return list.clamp(working.offsets.getOrDefault(list == groups ? groupKey : rowKey, 0));
    }

    private void scroll(UiPrimitives.Scroll list, int next) {
        int first = list.clamp(next);
        if (first == offset(list) || !commitInputs()) return;
        working.offsets.put(list == groups ? groupKey : rowKey, first);
        rebuildWidgets();
    }

    public boolean mouseScrolled(double x, double y, double delta) {
        return mouseScrolled(x, y, 0, delta);
    }

    public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        if (working.waiting || delta == 0) return false;
        var list = groups.over((int) x, (int) y) ? groups : rows;
        if (!list.over((int) x, (int) y) || list.max() == 0) return false;
        scroll(list, list.wheel(offset(list), delta));
        return true;
    }

    @Override boolean pressTrack(double x, double y, int button) {
        if (button != 0 || working.waiting) return false;
        draggingGroups = groups.track((int) x, (int) y);
        var list = draggingGroups ? groups : rows;
        if (!list.track((int) x, (int) y)) return false;
        dragging = true;
        grab = list.grab(offset(list), (int) y);
        if ((int) y - grab != list.top(offset(list))) dragTrack(y);
        return true;
    }

    @Override boolean dragTrack(double y) {
        if (!dragging) return false;
        var list = draggingGroups ? groups : rows;
        scroll(list, list.drag((int) y - grab));
        return true;
    }

    @Override void releaseTrack() { dragging = false; }
}
