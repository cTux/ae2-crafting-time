package com.ctux.ae2craftingtime.testdriver;

import com.ctux.ae2craftingtime.core.IntegrationCatalog;
import com.ctux.ae2craftingtime.core.CoreIntegrationCatalog;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Host preflight reads the exact catalogue packaged with the candidate artifacts. */
public final class SmokeAdapterCatalog {
    private SmokeAdapterCatalog() {}

    static Map<String, String> newest(String target) {
        return newest(target, false);
    }

    static Map<String, String> newest(String target, boolean splitCore) {
        var result = new LinkedHashMap<String, String>();
        var coreDependencies = CoreIntegrationCatalog.CANDIDATES.stream()
                .map(candidate -> candidate.dependency()).collect(Collectors.toSet());
        for (var candidate : IntegrationCatalog.CANDIDATES) {
            if (candidate.targets().contains(target)
                    && (!splitCore || !coreDependencies.contains(candidate.dependency()))) {
                result.putIfAbsent(candidate.dependency(), candidate.variant());
            }
        }
        if (splitCore) for (var candidate : CoreIntegrationCatalog.CANDIDATES) {
            if (candidate.targets().contains(target))
                result.putIfAbsent(candidate.dependency(), candidate.variant());
        }
        return result;
    }

    public static void main(String[] arguments) {
        if (arguments.length < 1 || arguments.length > 2
                || (arguments.length == 2 && !arguments[1].equals("--split-core")))
            throw new IllegalArgumentException("Expected target and optional --split-core");
        newest(arguments[0], arguments.length == 2)
                .forEach((dependency, variant) -> System.out.println(dependency + "\t" + variant));
    }
}
