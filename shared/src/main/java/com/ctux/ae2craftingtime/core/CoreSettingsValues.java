package com.ctux.ae2craftingtime.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Converts Core's owner values to the pre-split engine model without Time keys. */
public final class CoreSettingsValues {
    public static final SplitSettingsRegistry REGISTRY = new SplitSettingsRegistry();

    public static ServerConfig server(Map<String, String> values) {
        var config = new ServerConfig();
        for (var entry : REGISTRY.visible(Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.SERVER)) {
            if (!values.containsKey(entry.id()) && !entry.owner().equals(SplitSettingsRegistry.CORE)) continue;
            var value = entry.validate(values.getOrDefault(entry.id(), entry.defaultValue()));
            for (var feature : OptionFeature.values()) {
                if (feature.owner() == OptionFeature.Owner.SERVER && feature.key().equals(entry.key())) {
                    config.features().setEnabled(feature, Boolean.parseBoolean(value));
                    break;
                }
            }
            switch (entry.key()) {
                case "maxSamples" -> config.setMaxSamples(Integer.parseInt(value));
                case "outlierMultiplier" -> config.setOutlierMultiplier(Double.parseDouble(value));
                case "minimumNoProgressSeconds" -> config.setMinimumNoProgressSeconds(Integer.parseInt(value));
                case "typicalDurationMultiplier" -> config.setTypicalDurationMultiplier(Double.parseDouble(value));
                default -> { }
            }
        }
        return config;
    }

    public static Map<String, String> server(ServerConfig config) {
        return server(config, Set.of(SplitSettingsRegistry.CORE));
    }

    public static Map<String, String> server(ServerConfig config, Set<String> owners) {
        var values = new LinkedHashMap<String, String>();
        for (var entry : REGISTRY.visible(owners, SplitSettingsRegistry.Scope.SERVER)) {
            String value = switch (entry.key()) {
                case "maxSamples" -> Integer.toString(config.maxSamples());
                case "outlierMultiplier" -> Double.toString(config.outlierMultiplier());
                case "minimumNoProgressSeconds" -> Integer.toString(config.minimumNoProgressSeconds());
                case "typicalDurationMultiplier" -> Double.toString(config.typicalDurationMultiplier());
                default -> {
                    var feature = java.util.Arrays.stream(OptionFeature.values())
                            .filter(candidate -> candidate.owner() == OptionFeature.Owner.SERVER
                                    && candidate.key().equals(entry.key())).findFirst().orElseThrow();
                    yield Boolean.toString(config.features().enabled(feature));
                }
            };
            values.put(entry.id(), value);
        }
        return Map.copyOf(values);
    }

    public static ClientConfig client(Map<String, String> values) {
        var config = new ClientConfig();
        for (var entry : REGISTRY.visible(Set.of(SplitSettingsRegistry.CORE), SplitSettingsRegistry.Scope.CLIENT)) {
            var value = entry.validate(values.getOrDefault(entry.id(), entry.defaultValue()));
            for (var feature : OptionFeature.values()) {
                if (feature.owner() == OptionFeature.Owner.CLIENT && feature.key().equals(entry.key()))
                    config.features().setEnabled(feature, Boolean.parseBoolean(value));
            }
            if (entry.key().equals("badgeOpacity")) config.setBadgeOpacity(Integer.parseInt(value));
            if (entry.key().equals(ClientConfigFile.colorKey(ClientConfig.Color.BADGE)))
                config.setColor(ClientConfig.Color.BADGE, Integer.parseInt(value.substring(1), 16));
        }
        return config;
    }

    public static Map<String, String> client(ClientConfig config) {
        var values = new LinkedHashMap<String, String>();
        for (var entry : REGISTRY.visible(Set.of(SplitSettingsRegistry.CORE), SplitSettingsRegistry.Scope.CLIENT)) {
            String value;
            if (entry.key().equals("badgeOpacity")) value = Integer.toString(config.badgeOpacity());
            else if (entry.key().equals(ClientConfigFile.colorKey(ClientConfig.Color.BADGE)))
                value = String.format("#%06X", config.color(ClientConfig.Color.BADGE));
            else {
                var feature = java.util.Arrays.stream(OptionFeature.values())
                        .filter(candidate -> candidate.owner() == OptionFeature.Owner.CLIENT
                                && candidate.key().equals(entry.key())).findFirst().orElseThrow();
                value = Boolean.toString(config.features().enabled(feature));
            }
            values.put(entry.id(), value);
        }
        return Map.copyOf(values);
    }

    private CoreSettingsValues() { }
}
