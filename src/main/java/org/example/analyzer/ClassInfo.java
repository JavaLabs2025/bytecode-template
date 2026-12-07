package org.example.analyzer;

import java.util.List;

public record ClassInfo(String name, String superName, List<String> interfaces,
                        int access, int fieldCount, List<MethodInfo> methods) {

    public ClassInfo {
        interfaces = List.copyOf(interfaces);
        methods = List.copyOf(methods);
    }
}
