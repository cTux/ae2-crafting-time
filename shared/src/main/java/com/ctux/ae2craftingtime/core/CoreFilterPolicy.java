package com.ctux.ae2craftingtime.core;

import java.util.Locale;

/** Pure option policy shared by native collection and focused regression tests. */
public final class CoreFilterPolicy {
    public static boolean scopeEnabled(String className, FeatureOptions features) {
        if (className.startsWith("net.pedroksl.advanced_ae.")) return features.enabled(OptionFeature.ADVANCED_AE);
        if (className.startsWith("com.fish_dan_.data_energistics.common.crafting.trinity."))
            return features.enabled(OptionFeature.DATA_ENERGISTICS_TRINITY);
        if (className.startsWith("cn.dancingsnow.neoecoae.")) return features.enabled(OptionFeature.NEO_ECO);
        if (className.startsWith("com.moakiee.ae2lt.")) return features.enabled(OptionFeature.AE2_LIGHTNING_TECH);
        return true;
    }

    public static boolean keyEnabled(String className, FeatureOptions features) {
        return !className.toLowerCase(Locale.ROOT).contains("mekanism")
                || features.enabled(OptionFeature.APPLIED_MEKANISTICS);
    }

    private CoreFilterPolicy() { }
}
