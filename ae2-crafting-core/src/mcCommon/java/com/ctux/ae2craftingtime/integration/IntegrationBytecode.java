package com.ctux.ae2craftingtime.integration;

import com.ctux.ae2craftingtime.core.IntegrationContract;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

public final class IntegrationBytecode {
    private IntegrationBytecode() {}

    public static IntegrationContract.ClassInfo describe(ClassNode node) {
        var members = new HashMap<String, List<String>>();
        node.fields.forEach(field -> members.computeIfAbsent("field:" + field.name, key -> new ArrayList<>())
                .add(field.desc));
        node.methods.forEach(method -> {
            members.computeIfAbsent("method:" + method.name, key -> new ArrayList<>()).add(method.desc);
            if ((method.access & Opcodes.ACC_STATIC) != 0)
                members.computeIfAbsent("static:method:" + method.name, key -> new ArrayList<>()).add(method.desc);
        });
        node.methods.forEach(method -> {
            var counts = new HashMap<String, Integer>();
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call) {
                    var key = "call:" + method.name + method.desc + "->" + call.owner + "#" + call.name + call.desc;
                    counts.merge(key, 1, Integer::sum);
                }
            }
            counts.forEach((key, count) -> members.put(key, List.of(Integer.toString(count))));
        });
        return new IntegrationContract.ClassInfo(node.superName, members);
    }
}
