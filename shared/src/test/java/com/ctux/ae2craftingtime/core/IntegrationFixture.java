package com.ctux.ae2craftingtime.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

record IntegrationFixture(String target, String dependency, String variant,
        Map<String, IntegrationContract.ClassInfo> classes) {
    static IntegrationFixture load(String name) throws IOException {
        String path = "/integration-contracts/" + name + ".tsv";
        try (var input = Objects.requireNonNull(IntegrationFixture.class.getResourceAsStream(path), path)) {
            var lines = new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            var identity = lines.get(0).substring(2).split("\t");
            var members = new HashMap<String, Map<String, List<String>>>();
            for (var line : lines) {
                if (line.startsWith("#")) continue;
                var row = line.split("\t");
                if (row[1].equals("class")) members.put(row[0], new HashMap<>());
                else members.get(row[0]).computeIfAbsent(row[1], key -> new ArrayList<>()).add(row[2]);
            }
            var classes = new HashMap<String, IntegrationContract.ClassInfo>();
            members.forEach((owner, values) -> classes.put(owner,
                    new IntegrationContract.ClassInfo("java/lang/Object", values)));
            return new IntegrationFixture(identity[0], identity[1], identity[2], Map.copyOf(classes));
        }
    }
}
