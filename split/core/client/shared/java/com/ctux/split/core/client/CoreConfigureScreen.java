package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.core.UiPrimitives;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Core-owned Configure surface; one draft survives Client/Server navigation. */
public final class CoreConfigureScreen extends com.ctux.ae2craftingtime.mc1201.OptionsBaseScreen {
    private static final int ROW_HEIGHT = 28;
    private static int nextRequestId = 1;
    private final Screen parent;
    private final Working working;
    private final SplitSettingsRegistry.Scope scope;
    private final String category;
    private final int page;
    private final Map<SplitSettingsRegistry.Entry, EditBox> inputs = new LinkedHashMap<>();
    private Button statusLine;
    private Button done;

    private static final class Working {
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
        this(parent, new Working(), SplitSettingsRegistry.Scope.CLIENT, null, 0);
    }

    private CoreConfigureScreen(Screen parent, Working working, SplitSettingsRegistry.Scope scope,
            String category, int page) {
        super(Component.translatable("config.ae2craftingcore.title"));
        this.parent = parent;
        this.working = working;
        this.scope = scope;
        this.category = category;
        this.page = page;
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
        if (!inputs.isEmpty()) commitInputs();
        inputs.clear();
        statusLine = null;
        int left = UiPrimitives.centeredLeft(width, 430);
        int right = Math.min(width - 4, left + 430);
        int sidebar = 104;
        int rows = UiPrimitives.rowsPerPage(height, 145, ROW_HEIGHT);
        var clientTab = addRenderableWidget(Button.builder(Component.translatable("config.ae2craftingcore.client"),
                button -> navigate(SplitSettingsRegistry.Scope.CLIENT, null, 0))
                .bounds(left, 30, 100, 20).build());
        clientTab.active = !working.waiting && scope != SplitSettingsRegistry.Scope.CLIENT;
        var serverTab = addRenderableWidget(Button.builder(Component.translatable("config.ae2craftingcore.server"),
                button -> navigate(SplitSettingsRegistry.Scope.SERVER, null, 0))
                .bounds(left + 105, 30, 100, 20).build());
        serverTab.active = !working.waiting && scope != SplitSettingsRegistry.Scope.SERVER;
        if (working.status != null) {
            statusLine = addRenderableWidget(Button.builder(Component.translatable(working.status), ignored -> { })
                    .bounds(left + 112, height - 79, right - left - 180, 20).build());
            statusLine.active = false;
            statusLine.setTooltip(Tooltip.create(Component.translatable(working.status)));
        }
        var groups = categories();
        String selected = currentCategory();
        int groupRows = Math.max(1, (height - 165) / 25);
        int selectedIndex = Math.max(0, groups.indexOf(selected));
        int groupStart = (selectedIndex / groupRows) * groupRows;
        for (int index = groupStart; index < Math.min(groups.size(), groupStart + groupRows); index++) {
            String group = groups.get(index);
            var tab = addRenderableWidget(Button.builder(Component.translatable("config." + (group.startsWith(SplitSettingsRegistry.TIME + ":")
                            ? SplitSettingsRegistry.CORE : group.substring(0, group.indexOf(':'))) + ".group."
                            + group.substring(group.indexOf(':') + 1)), button -> navigate(scope, group, 0))
                    .bounds(left, 61 + (index - groupStart) * 25, sidebar, 20).build());
            tab.active = !working.waiting && !group.equals(selected);
        }
        if (groupStart > 0) addRenderableWidget(Button.builder(Component.literal("<"), button ->
                navigate(scope, groups.get(groupStart - 1), 0))
                .bounds(left, height - 84, 24, 20).build());
        if (groupStart + groupRows < groups.size()) addRenderableWidget(Button.builder(Component.literal(">"), button ->
                navigate(scope, groups.get(groupStart + groupRows), 0))
                .bounds(left + 28, height - 84, 24, 20).build());
        var visible = entries(scope).stream().filter(entry -> entry.category().equals(selected)).toList();
        for (int index = page * rows; index < Math.min(visible.size(), (page + 1) * rows); index++) {
            var entry = visible.get(index);
            int x = left + sidebar + 8;
            int y = 61 + (index - page * rows) * ROW_HEIGHT;
            int rowWidth = right - x;
            String value = workingValue(entry);
            if (entry.kind() == SplitSettingsRegistry.Kind.BOOLEAN) {
                var button = addRenderableWidget(Button.builder(label(entry).copy().append(": ")
                        .append(Component.translatable(Boolean.parseBoolean(value) ? "options.on" : "options.off")),
                        pressed -> {
                            values().put(entry.id(), Boolean.toString(!Boolean.parseBoolean(workingValue(entry))));
                            navigate(scope, selected, page);
                        }).bounds(x, y, rowWidth, 23).build());
                button.active = editable();
                button.setTooltip(Tooltip.create(Component.translatable(
                        scope == SplitSettingsRegistry.Scope.CLIENT
                                ? "config.ae2craftingcore.client_help" : "config.ae2craftingcore.server_help",
                        label(entry), entry.defaultValue())));
            } else {
                var caption = addRenderableWidget(Button.builder(label(entry), ignored -> { })
                        .bounds(x, y, rowWidth - 84, 23).build());
                caption.active = false;
                var input = new EditBox(font, x + rowWidth - 80, y, 80, 23, label(entry));
                input.setMaxLength(32);
                input.setValue(value);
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
        if (page > 0) addRenderableWidget(Button.builder(Component.literal("<"), button ->
                navigate(scope, selected, page - 1)).bounds(right - 56, height - 84, 24, 20).build());
        if ((page + 1) * rows < visible.size()) addRenderableWidget(Button.builder(Component.literal(">"), button ->
                navigate(scope, selected, page + 1)).bounds(right - 28, height - 84, 24, 20).build());
        if (scope == SplitSettingsRegistry.Scope.SERVER && !working.waiting
                && (working.source == null || !working.source.editable()) && working.status == null) {
            var unavailable = addRenderableWidget(Button.builder(Component.translatable(
                    working.source == null ? "config.ae2craftingcore.unavailable" : "config.ae2craftingcore.read_only"),
                    ignored -> { }).bounds(left + 112, height - 79, right - left - 180, 20).build());
            unavailable.active = false;
        }
        var reset = addRenderableWidget(Button.builder(Component.translatable("config.ae2craftingcore.reset_group"),
                button -> {
                    if (working.waiting || !commitInputs()) return;
                    for (var entry : entries(scope))
                        if (entry.category().equals(selected)) values().put(entry.id(), entry.defaultValue());
                    Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent, working, scope, selected, 0));
                }).bounds(left, height - 54, 100, 20).build());
        reset.active = editable();
        var resetAll = addRenderableWidget(Button.builder(Component.translatable("config.ae2craftingcore.reset_all"),
                button -> {
                    if (working.waiting || !commitInputs()) return;
                    for (var entry : entries(SplitSettingsRegistry.Scope.CLIENT))
                        working.client.put(entry.id(), entry.defaultValue());
                    if (working.source != null && working.source.editable())
                        for (var entry : entries(SplitSettingsRegistry.Scope.SERVER))
                            working.server.put(entry.id(), entry.defaultValue());
                    Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent, working, scope, selected, 0));
                }).bounds(left + 104, height - 54, 84, 20).build());
        resetAll.active = !working.waiting && !working.refreshRequired;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(right - 158, height - 54, 76, 20).build());
        done = addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> save())
                .bounds(right - 78, height - 54, 76, 20).build());
        if (working.refreshRequired) done.setMessage(Component.translatable("config.ae2craftingcore.refresh"));
        if (working.waiting) done.active = false;
    }

    private Component label(SplitSettingsRegistry.Entry entry) {
        if (entry.kind() == SplitSettingsRegistry.Kind.COLOR
                && entry.key().endsWith("Color")
                && (entry.owner().equals(SplitSettingsRegistry.TIME) || entry.owner().equals(SplitSettingsRegistry.CORE)))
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
            return true;
        } catch (IllegalArgumentException error) {
            working.status = "config.ae2craftingcore.invalid";
            showStatus();
            if (done != null) done.setTooltip(Tooltip.create(Component.translatable(working.status)));
            return false;
        }
    }
    private void navigate(SplitSettingsRegistry.Scope nextScope, String nextCategory, int nextPage) {
        if (working.waiting || !commitInputs()) return;
        Minecraft.getInstance().setScreen(new CoreConfigureScreen(parent, working, nextScope,
                nextCategory, nextPage));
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
    private void showStatus() {
        if (statusLine == null) {
            int left = UiPrimitives.centeredLeft(width, 430);
            int right = Math.min(width - 4, left + 430);
            statusLine = addRenderableWidget(Button.builder(Component.translatable(working.status), ignored -> { })
                    .bounds(left + 112, height - 79, right - left - 180, 20).build());
            statusLine.active = false;
            statusLine.setTooltip(Tooltip.create(Component.translatable(working.status)));
        } else statusLine.setMessage(Component.translatable(working.status));
        statusLine.setTooltip(Tooltip.create(Component.translatable(working.status)));
    }
}
