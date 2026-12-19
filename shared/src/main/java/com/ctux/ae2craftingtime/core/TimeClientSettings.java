package com.ctux.ae2craftingtime.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Maps Time-owned settings onto the existing presentation model. */
public final class TimeClientSettings {
    public static ClientConfig read(Map<String, String> values) {
        var config = CoreSettingsValues.client(values);
        for (var entry : CoreSettingsValues.REGISTRY.visible(Set.of(SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.CLIENT)) {
            var value = entry.validate(values.getOrDefault(entry.id(), entry.defaultValue()));
            if (entry.key().equals("planSort")) config.setPlanSort(Integer.parseInt(value));
            else if (entry.key().equals("statusSort")) config.setStatusSort(Integer.parseInt(value));
            else if (entry.kind() == SplitSettingsRegistry.Kind.COLOR) {
                for (var color : ClientConfig.Color.values())
                    if (ClientConfigFile.colorKey(color).equals(entry.key()))
                        config.setColor(color, Integer.parseInt(value.substring(1), 16));
            } else {
                for (var feature : OptionFeature.values())
                    if (feature.owner() == OptionFeature.Owner.CLIENT && feature.key().equals(entry.key()))
                        config.features().setEnabled(feature, Boolean.parseBoolean(value));
            }
        }
        return config;
    }

    public static Map<String, String> write(ClientConfig config) {
        var result = new LinkedHashMap<String, String>();
        result.putAll(CoreSettingsValues.client(config));
        for (var entry : CoreSettingsValues.REGISTRY.visible(Set.of(SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.CLIENT)) {
            String value;
            if (entry.key().equals("planSort")) value = Integer.toString(config.planSort());
            else if (entry.key().equals("statusSort")) value = Integer.toString(config.statusSort());
            else if (entry.kind() == SplitSettingsRegistry.Kind.COLOR) {
                ClientConfig.Color color = null;
                for (var candidate : ClientConfig.Color.values())
                    if (ClientConfigFile.colorKey(candidate).equals(entry.key())) color = candidate;
                if (color == null) throw new IllegalStateException("unknown Time color " + entry.key());
                value = String.format(java.util.Locale.ROOT, "#%06X", config.color(color));
            } else {
                OptionFeature feature = null;
                for (var candidate : OptionFeature.values())
                    if (candidate.owner() == OptionFeature.Owner.CLIENT && candidate.key().equals(entry.key()))
                        feature = candidate;
                if (feature == null) throw new IllegalStateException("unknown Time feature " + entry.key());
                value = Boolean.toString(config.features().enabled(feature));
            }
            result.put(entry.id(), value);
        }
        return Map.copyOf(result);
    }
    private TimeClientSettings() { }
}
