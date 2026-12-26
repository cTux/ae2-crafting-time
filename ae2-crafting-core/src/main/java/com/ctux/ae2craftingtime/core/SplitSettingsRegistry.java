package com.ctux.ae2craftingtime.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Stable owner identities and validated values shared by the settings UI and wire. */
public final class SplitSettingsRegistry {
    public static final String CORE = "ae2craftingcore";
    public static final String TIME = "ae2craftingtime";
    public enum Scope { CLIENT, SERVER }
    public enum Kind { BOOLEAN, INTEGER, DECIMAL, COLOR }

    public record Entry(String id, String category, Scope scope, Kind kind, String defaultValue,
            int order, double minimum, double maximum) {
        public String owner() { return id.substring(0, id.indexOf(':')); }
        public String key() { return id.substring(id.indexOf(':') + 1); }
        public String validate(String value) {
            if (value == null || value.length() > 32) throw new IllegalArgumentException("value length");
            return switch (kind) {
                case BOOLEAN -> {
                    if (!value.equals("true") && !value.equals("false")) throw new IllegalArgumentException(id);
                    yield value;
                }
                case INTEGER -> {
                    int number = Integer.parseInt(value);
                    if (number < minimum || number > maximum) throw new IllegalArgumentException(id);
                    yield Integer.toString(number);
                }
                case DECIMAL -> {
                    double number = Double.parseDouble(value);
                    if (!Double.isFinite(number) || number < minimum || number > maximum)
                        throw new IllegalArgumentException(id);
                    yield Double.toString(number);
                }
                case COLOR -> {
                    String color = value;
                    if (!color.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException(id);
                    yield color.toUpperCase(java.util.Locale.ROOT);
                }
            };
        }
    }

    private static final LinkedHashMap<String, Entry> BUILTINS = builtins();
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>(BUILTINS);

    private static LinkedHashMap<String, Entry> builtins() {
        var result = new LinkedHashMap<String, Entry>();
        int order = 0;
        for (var feature : OptionFeature.values()) {
            String owner = ownerOf(feature);
            String category = owner + ":" + feature.group().name().toLowerCase(java.util.Locale.ROOT);
            var entry = new Entry(owner + ":" + feature.key(), category,
                    feature.owner() == OptionFeature.Owner.CLIENT ? Scope.CLIENT : Scope.SERVER,
                    Kind.BOOLEAN, Boolean.toString(new FeatureOptions(feature.owner()).enabled(feature)),
                    order++, 0, 0);
            result.put(entry.id(), entry);
        }
        order = add(result, CORE, Scope.CLIENT, "appearance", "badgeOpacity", Kind.INTEGER, "176", order, 0, 255);
        order = add(result, CORE, Scope.SERVER, "advanced", "maxSamples", Kind.INTEGER, "10", order, 1, 100);
        order = add(result, CORE, Scope.SERVER, "advanced", "outlierMultiplier", Kind.DECIMAL, "4.0", order, 1, 1000);
        order = add(result, CORE, Scope.SERVER, "advanced", "minimumNoProgressSeconds", Kind.INTEGER, "10", order, 1, 3600);
        order = add(result, CORE, Scope.SERVER, "advanced", "typicalDurationMultiplier", Kind.DECIMAL, "2.0", order, 1, 1000);
        order = add(result, TIME, Scope.CLIENT, "controls", "planSort", Kind.INTEGER, "2", order, 0, 2);
        order = add(result, TIME, Scope.CLIENT, "controls", "statusSort", Kind.INTEGER, "2", order, 0, 2);
        for (var color : ClientConfig.Color.values()) {
            String owner = color == ClientConfig.Color.BADGE ? CORE : TIME;
            // Display every appearance control together while each value retains
            // its original owner and owner-specific storage file.
            var entry = new Entry(owner + ":" + ClientConfigFile.colorKey(color), CORE + ":appearance",
                    Scope.CLIENT, Kind.COLOR, String.format("#%06X", color.defaultRgb()), order++, 0, 0);
            result.put(entry.id(), entry);
        }
        return result;
    }

    private static int add(Map<String, Entry> entries, String owner, Scope scope, String category,
            String key, Kind kind, String initial, int order, double min, double max) {
        var entry = new Entry(owner + ":" + key, owner + ":" + category, scope, kind, initial,
                order, min, max);
        entries.put(entry.id(), entry);
        return order + 1;
    }

    public static String ownerOf(OptionFeature feature) {
        return switch (feature) {
            case NOTIFY_ON_DELAYED, SHOW_CHAT_MESSAGES,
                    PLAN_ROWS, INSTANT_STATUS, PLAN_TOTAL, STATUS_ROWS, COMPACT_STATUS_AMOUNTS,
                    COMPACT_HOVER_NUMBERS, STATUS_TOTAL, CPU_CARD_TOTAL, CRAFTING_TREE, ME_REQUESTER,
                    TTC_COLORS, ACCURACY_DETAILS, DETAILED_TOOLTIPS, CONTROL_HINTS, WAITING_STATUS,
                    COLLECTING_STATUS, DELAYED_STATUS, CHANCE_OUTPUT_STATUS, RECURRENT_STATUS,
                    NO_PROVIDER_STATUS, NO_POWER_STATUS, NO_SPACE_STATUS, NO_CHANNEL_STATUS,
                    NO_TARGET_STATUS, INPUT_BLOCKED_STATUS, RECEIVE_CRAFT_WARNINGS,
                    PLAN_SORT_CONTROL, STATUS_SORT_CONTROL, CPU_SORT_CONTROL, TTC_DETAILS_CLICK,
                    RESET_HISTORY_CLICK, PROVIDER_LOCATE_CLICK -> TIME;
            default -> CORE;
        };
    }

    public synchronized void register(Entry entry) {
        addValidated(entries, entry);
    }

    /** Publish a contributor's complete schema as one snapshot to concurrent readers. */
    public synchronized void registerAll(Collection<Entry> additions) {
        var staged = new LinkedHashMap<>(entries);
        for (var entry : additions) addValidated(staged, entry);
        entries.clear();
        entries.putAll(staged);
    }

    private static void addValidated(Map<String, Entry> entries, Entry entry) {
        if (entry == null || entry.id() == null || entry.category() == null
                || entry.scope() == null || entry.kind() == null || !entry.id().matches("[a-z0-9_]+:[a-zA-Z][a-zA-Z0-9]*")
                || !entry.category().matches("[a-z0-9_]+:[a-z_]+")
                || entry.category().length() > 64
                || (!entry.owner().equals(entry.category().substring(0, entry.category().indexOf(':')))
                    && entries.values().stream().noneMatch(existing -> existing.scope() == entry.scope()
                            && existing.category().equals(entry.category())))
                || entry.id().length() > 64 || entries.containsKey(entry.id()))
            throw new IllegalArgumentException("invalid or duplicate setting identity");
        if (!Double.isFinite(entry.minimum()) || !Double.isFinite(entry.maximum())
                || entry.minimum() > entry.maximum()
                || (entry.scope() == Scope.SERVER
                    && entries.values().stream().filter(existing -> existing.scope() == Scope.SERVER).count() >= 64))
            throw new IllegalArgumentException("invalid range or server settings capacity exceeded");
        entry.validate(entry.defaultValue());
        entries.put(entry.id(), entry);
    }

    public synchronized Entry require(String id, Scope scope) {
        var entry = entries.get(id);
        if (entry == null || entry.scope() != scope) throw new IllegalArgumentException("unknown setting " + id);
        return entry;
    }

    public synchronized List<Entry> visible(Set<String> installedOwners, Scope scope) {
        return entries.values().stream().filter(entry -> entry.scope() == scope
                && installedOwners.contains(entry.owner())).sorted(Comparator.comparingInt(Entry::order)
                .thenComparing(Entry::id)).toList();
    }

    public synchronized List<String> categories(Set<String> installedOwners, Scope scope) {
        var result = new ArrayList<String>();
        for (var entry : visible(installedOwners, scope)) if (!result.contains(entry.category()))
            result.add(entry.category());
        return List.copyOf(result);
    }

    public static List<Entry> builtInEntries() { return List.copyOf(BUILTINS.values()); }

    public SplitSettingsRegistry() { }
}
