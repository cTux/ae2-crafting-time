package com.ctux.split.core.driver;

import com.ctux.ae2craftingtime.core.CoreIntegrationCatalog;
import com.ctux.ae2craftingtime.core.IntegrationContract;
import com.ctux.ae2craftingtime.core.IntegrationSelection;
import com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin;
import java.util.HashMap;
import java.util.List;

/** Driver-only missing-member projection over live addon bytecode; production selection is untouched. */
public final class CoreMissingContractProjection {
    public static IntegrationSelection.Decision check(String dependency, String variant, String missingMember,
            String installedVersion) {
        var candidate = CoreIntegrationCatalog.CANDIDATES.stream()
                .filter(value -> value.dependency().equals(dependency) && value.variant().equals(variant) &&
                        value.targets().contains(CoreDriverTarget.ID))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("unreviewed Core negative variant"));
        var removed = candidate.contract().stream().filter(value -> value.member().equals(missingMember))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("unreviewed Core negative member"));
        if (IntegrationContract.check(candidate.contract(), CoreIntegrationMixinPlugin::bytecode) != null)
            throw new IllegalStateException("Installed Core adapter does not satisfy its baseline contract");
        var projected = new IntegrationSelection(List.of(candidate), CoreDriverTarget.ID, false,
                id -> installedVersion, value -> IntegrationContract.check(value.contract(), owner -> {
                    var info = CoreIntegrationMixinPlugin.bytecode(owner);
                    if (info == null || !owner.equals(removed.owner())) return info;
                    var members = new HashMap<>(info.members());
                    members.remove(missingMember);
                    return new IntegrationContract.ClassInfo(info.superName(), members);
                }), ignored -> { });
        var firstMixin = candidate.mixins().iterator().next();
        if (projected.shouldApply(firstMixin))
            throw new IllegalStateException("Missing-member projection unexpectedly selected the adapter");
        var decision = projected.snapshot().get(dependency);
        if (decision == null || !decision.reason().equals("no_compatible_variant") ||
                decision.rejected().stream().noneMatch(reason -> reason.contains(missingMember)))
            throw new IllegalStateException("Missing-member projection was not diagnosed: " + decision);
        return decision;
    }
    private CoreMissingContractProjection() { }
}
