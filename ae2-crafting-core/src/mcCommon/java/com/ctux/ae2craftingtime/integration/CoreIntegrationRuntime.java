package com.ctux.ae2craftingtime.integration;

import com.ctux.ae2craftingtime.mc1201.CoreEventSink;
import com.ctux.ae2craftingtime.mc1201.IntegrationLog;

/** Connects optional data observations to the one Core profiler. */
public final class CoreIntegrationRuntime {
    public static void initialize(String loader) {
        CoreEventSink.install((id, capability) -> IntegrationLog.cpu(
                id.equals("ae2craftingtime") ? "ae2craftingcore" : id, capability));
        CoreEventSink.installNormalized(IntegrationLog::normalized);
        // Core reports server data capabilities even when loaded in a client process.
        IntegrationLog.start(IntegrationPlatform.TARGET, false, loader,
                IntegrationPlatform::version, CoreIntegrationMixinPlugin.snapshot(), "ae2craftingcore");
        IntegrationLog.summary();
    }

    private CoreIntegrationRuntime() { }
}
