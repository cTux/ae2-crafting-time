package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CoreFilterPolicyTest {
    @Test
    void disabledOptionalScopesDoNotSuppressNativeCpu() {
        var features = new FeatureOptions(OptionFeature.Owner.SERVER);
        features.setEnabled(OptionFeature.ADVANCED_AE, false);
        features.setEnabled(OptionFeature.NEO_ECO, false);
        features.setEnabled(OptionFeature.AE2_LIGHTNING_TECH, false);
        var trinity = "com.fish_dan_.data_energistics.common.crafting.trinity.execution.cpu.TrinityDataCoreVirtualCpu";
        assertTrue(CoreFilterPolicy.scopeEnabled(trinity, features));
        features.setEnabled(OptionFeature.DATA_ENERGISTICS_TRINITY, false);
        assertFalse(CoreFilterPolicy.scopeEnabled(trinity, features));

        assertFalse(CoreFilterPolicy.scopeEnabled("net.pedroksl.advanced_ae.logic.Cpu", features));
        assertFalse(CoreFilterPolicy.scopeEnabled("cn.dancingsnow.neoecoae.logic.Cpu", features));
        assertFalse(CoreFilterPolicy.scopeEnabled("com.moakiee.ae2lt.logic.Cpu", features));
        assertTrue(CoreFilterPolicy.scopeEnabled("appeng.me.cluster.implementations.CraftingCPUCluster", features));
        features.setEnabled(OptionFeature.ADVANCED_AE, true);
        assertTrue(CoreFilterPolicy.scopeEnabled("net.pedroksl.advanced_ae.logic.Cpu", features));
    }

    @Test
    void disabledChemicalKeysDoNotSuppressNativeItemKeys() {
        var features = new FeatureOptions(OptionFeature.Owner.SERVER);
        features.setEnabled(OptionFeature.APPLIED_MEKANISTICS, false);

        assertFalse(CoreFilterPolicy.keyEnabled("mekanism.common.integration.ae2.ChemicalKey", features));
        assertFalse(CoreFilterPolicy.keyEnabled("Mekanism.ChemicalKey", features));
        assertTrue(CoreFilterPolicy.keyEnabled("appeng.api.stacks.AEItemKey", features));
        features.setEnabled(OptionFeature.APPLIED_MEKANISTICS, true);
        assertTrue(CoreFilterPolicy.keyEnabled("mekanism.common.integration.ae2.ChemicalKey", features));
    }
}
