package com.ctux.ae2craftingtime.testdriver;

import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.mc1201.ClientOptionsRuntime;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;

/** Clicks the installed Configure surface; never mutates the Core draft directly. */
final class TimeDriverConfigure {
    private static final String CORE_SCREEN = "com.ctux.split.core.client.CoreConfigureScreen";

    static boolean split() { return ServerOptionsRuntime.coreOwnership(); }
    static Screen screen(Screen parent) { return ClientOptionsRuntime.configure(parent); }
    static Screen serverScreen(Screen parent) {
        return split() ? ClientOptionsRuntime.configure(parent)
                : new com.ctux.ae2craftingtime.mc1201.ServerOptionsScreen(parent);
    }
    static boolean open(Screen screen) {
        return split() ? screen != null && screen.getClass().getName().equals(CORE_SCREEN)
                : screen instanceof com.ctux.ae2craftingtime.mc1201.OptionsScreen;
    }
    static boolean serverOpen(Screen screen) {
        return split() ? open(screen)
                : screen instanceof com.ctux.ae2craftingtime.mc1201.ServerOptionsScreen;
    }
    static Button serverBoolean(Minecraft minecraft, String label) {
        if (!split()) return button(minecraft.screen, label);
        var serverTab = exact(minecraft.screen, I18n.get("config.ae2craftingcore.server"));
        if (serverTab == null) throw new IllegalStateException("Core Configure server tab missing");
        if (serverTab.active) { click(minecraft, serverTab); return null; }
        var key = label.startsWith("Allow crafting suspension") ? "craftingSuspension" :
                label.startsWith("Profiling and TTC") ? "enabled" : null;
        if (key == null) throw new IllegalArgumentException("Unknown server setting " + label);
        var found = button(minecraft.screen, I18n.get("config.ae2craftingcore." + key) + ": ");
        if (found != null) return found;
        seekPage(minecraft, key, SplitSettingsRegistry.Scope.SERVER);
        return null;
    }
    static String label(String key) {
        return I18n.get("config." + (split() ? "ae2craftingcore" : "ae2craftingtime") + "." + key);
    }
    static String action(String key) {
        return I18n.get(key.startsWith("config.ae2craftingtime.") && split()
                ? key.replace("config.ae2craftingtime.", "config.ae2craftingcore.") : key);
    }
    static Button seekBoolean(Minecraft minecraft, String key) {
        if (split() && !selectCategory(minecraft, key)) return null;
        var button = button(minecraft.screen, label(key) + ": ");
        if (button != null) return button;
        if (split()) {
            seekPage(minecraft, key);
        }
        return null;
    }
    static EditBox seekInput(Minecraft minecraft, String key) {
        if (!split() || !selectCategory(minecraft, key)) return null;
        var label = label(key);
        for (var child : minecraft.screen.children())
            if (child instanceof EditBox input && input.getMessage().getString().equals(label)) return input;
        seekPage(minecraft, key);
        return null;
    }
    private static void seekPage(Minecraft minecraft, String key) {
        seekPage(minecraft, key, SplitSettingsRegistry.Scope.CLIENT);
    }
    private static void seekPage(Minecraft minecraft, String key, SplitSettingsRegistry.Scope scope) {
        var entries = SplitSettingsRegistry.builtInEntries().stream()
                .filter(entry -> entry.scope() == scope).toList();
        int desired = -1, firstVisible = -1;
        for (int index = 0; index < entries.size(); index++) {
            var entry = entries.get(index);
            if (entry.key().equals(key)) desired = index;
            String text = entry.kind() == SplitSettingsRegistry.Kind.COLOR
                    ? action("config.ae2craftingtime.color." + entry.key().replace("Color", ""))
                    : label(entry.key());
            if (firstVisible < 0 && (exact(minecraft.screen, text) != null
                    || button(minecraft.screen, text + ": ") != null)) firstVisible = index;
        }
        var arrow = pageArrow(minecraft.screen, desired >= firstVisible);
        if (desired < 0 || firstVisible < 0 || arrow == null)
            throw new IllegalStateException("Configure field missing: " + key);
        click(minecraft, arrow);
    }
    static boolean selectCategory(Minecraft minecraft, String key) {
        if (!split()) return true;
        var registry = new SplitSettingsRegistry();
        var entry = registry.require(key.equals("badgeOpacity") || key.equals("badgeColor") ||
                key.equals("textShadow") || key.equals("showEmoji") || key.equals("badgeBackground")
                ? SplitSettingsRegistry.CORE + ":" + key : SplitSettingsRegistry.TIME + ":" + key,
                SplitSettingsRegistry.Scope.CLIENT);
        var category = entry.category();
        var categoryLabel = I18n.get("config.ae2craftingcore.group."
                + category.substring(category.indexOf(':') + 1));
        var categories = registry.categories(java.util.Set.of(SplitSettingsRegistry.CORE,
                SplitSettingsRegistry.TIME), SplitSettingsRegistry.Scope.CLIENT);
        var desiredIndex = categories.indexOf(category);
        if (desiredIndex < 0) throw new IllegalStateException("Configure category not registered: " + category);
        for (int i = 0; i < 8; i++) {
            var tab = exact(minecraft.screen, categoryLabel);
            if (tab != null) {
                if (tab.active) { click(minecraft, tab); return false; }
                return true;
            }
            int selectedIndex = -1;
            for (int index = 0; index < categories.size(); index++) {
                var candidate = categories.get(index);
                var label = I18n.get("config.ae2craftingcore.group."
                        + candidate.substring(candidate.indexOf(':') + 1));
                var visible = exact(minecraft.screen, label);
                if (visible != null && !visible.active) { selectedIndex = index; break; }
            }
            if (selectedIndex < 0) throw new IllegalStateException("Configure selected category missing");
            var forward = desiredIndex > selectedIndex;
            var arrow = sidebarArrow(minecraft.screen, forward);
            if (arrow == null) throw new IllegalStateException("Configure category missing: " + category);
            click(minecraft, arrow);
        }
        throw new IllegalStateException("Configure category page cycle: " + category);
    }
    static Button button(Screen screen, String prefix) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(value -> value.getMessage().getString().startsWith(prefix)).findFirst().orElse(null);
    }
    static Button exact(Screen screen, String text) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(value -> value.getMessage().getString().equals(text)).findFirst().orElse(null);
    }
    static Button pageArrow(Screen screen, boolean forward) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(value -> value.getMessage().getString().equals(forward ? ">" : "<")
                        && value.getX() >= screen.width / 2).findFirst().orElse(null);
    }
    static Button sidebarArrow(Screen screen, boolean forward) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(value -> value.getMessage().getString().equals(forward ? ">" : "<")
                        && value.getX() < screen.width / 2).findFirst().orElse(null);
    }
    static void click(Minecraft minecraft, Button button) {
        DriverPlatform.click(minecraft, button.getX() + Math.min(4, button.getWidth() / 2),
                button.getY() + Math.min(4, button.getHeight() / 2));
    }
    static void clickAction(Minecraft minecraft, String key) {
        var label = action(key);
        var button = exact(minecraft.screen, label);
        if (button == null) throw new IllegalStateException("Configure action missing: " + key);
        click(minecraft, button);
    }
    private TimeDriverConfigure() { }
}
