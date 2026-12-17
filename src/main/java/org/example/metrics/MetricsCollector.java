package org.example.metrics;

import java.util.Set;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

public class MetricsCollector extends ClassVisitor {
    private final Map<String, ClassInfo> classes = new HashMap<>();

    public MetricsCollector() {
        this(null);
    }

    public MetricsCollector(ClassVisitor next) {
        super(Opcodes.ASM9, next);
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        super.visit(version, access, name, signature, superName, interfaces);

        if (name.equals("module-info") || name.equals("package-info") || name.endsWith("/package-info")) {
            return;
        }

        classes.put(name, new ClassInfo(name, superName, access));
    }

    public InheritanceMetrics calculateInheritanceMetrics() {
        int maximumDepth = 0;
        long totalDepth = 0;
        int classCount = 0;

        for (ClassInfo classInfo : classes.values()) {
            if (classInfo.isInterface()) {
                continue;
            }

            int depth = inheritanceDepth(classInfo);
            maximumDepth = Math.max(maximumDepth, depth);
            totalDepth += depth;
            classCount++;
        }

        double averageDepth = classCount == 0 ? 0 : (double) totalDepth / classCount;
        return new InheritanceMetrics(maximumDepth, averageDepth);
    }

    private int inheritanceDepth(ClassInfo classInfo) {
        Set<String> visited = new HashSet<>();
        ClassInfo current = classInfo;
        int depth = 0;

        while (true) {
            if (!visited.add(current.name())) {
                throw new IllegalArgumentException("Circular inheritance involving " + current.name());
            }

            ClassInfo parent = classes.get(current.superName());
            if (parent == null || parent.isInterface()) {
                return depth;
            }

            current = parent;
            depth++;
        }
    }

    private record ClassInfo(String name, String superName, int access) {
        boolean isInterface() {
            return (access & Opcodes.ACC_INTERFACE) != 0;
        }
    }

    public record InheritanceMetrics(int maximumDepth, double averageDepth) {
    }
}
