package com.ctux.ae2craftingtime.integration;

/** Keep replacement CPU suspension decisions separate from the profiling catalogue. */
public final class ForgeSuspensionPlugin extends CoreIntegrationMixinPlugin {
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        if (name.equals("ReplacementCpuMenuMixin")) return ForgeSuspensionSelection.any();
        if (name.endsWith("CraftingSuspensionLogicMixin")
                && !name.equals("CraftingSuspensionLogicMixin"))
            return ForgeSuspensionSelection.applies(name, target);
        return super.shouldApplyMixin(target, mixin);
    }
}
