package org.example.metrics;

import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.AbcCollector.AbcReport;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class MetricsCollector extends ClassVisitor {
    private final Map<String, ClassInfo> classes = new HashMap<>();
    private final AbcCollector abcCollector = new AbcCollector();
    private ClassInfo currentClass;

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
            currentClass = null;
            return;
        }

        currentClass = new ClassInfo(name, superName, access, interfaces);
        abcCollector.beginClass();
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        MethodVisitor next = super.visitMethod(access, name, descriptor, signature, exceptions);
        if (currentClass == null) {
            return next;
        }

        currentClass.declaredMethods.put(new MethodKey(name, descriptor), access);
        return abcCollector.newMethodVisitor(api, next);
    }

    @Override
    public void visitEnd() {
        super.visitEnd();
        if (currentClass != null) {
            currentClass.abc = abcCollector.toMetrics();
            classes.put(currentClass.name, currentClass);
            currentClass = null;
        }
    }

    public AbcReport calculateAbcMetrics() {
        var byClass = new TreeMap<String, AbcMetrics>();
        long totalAssignments = 0;
        long totalBranches = 0;
        long totalConditions = 0;

        for (ClassInfo classInfo : classes.values()) {
            AbcMetrics abc = classInfo.abc;
            byClass.put(classInfo.name, abc);
            totalAssignments += abc.assignments();
            totalBranches += abc.branches();
            totalConditions += abc.conditions();
        }

        var project = new AbcMetrics(totalAssignments, totalBranches, totalConditions);
        return new AbcReport(Collections.unmodifiableMap(byClass), project);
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
            if (!visited.add(current.name)) {
                throw new IllegalArgumentException("Circular inheritance involving " + current.name);
            }

            ClassInfo parent = classes.get(current.superName);
            if (parent == null || parent.isInterface()) {
                return depth;
            }

            current = parent;
            depth++;
        }
    }

    private static final class ClassInfo {
        private final String name;
        private final String superName;
        private final int access;
        private final List<String> interfaces;
        private final Map<MethodKey, Integer> declaredMethods = new HashMap<>();
        private AbcMetrics abc;

        private ClassInfo(String name, String superName, int access, String[] interfaces) {
            this.name = name;
            this.superName = superName;
            this.access = access;
            this.interfaces = interfaces == null ? List.of() : List.of(interfaces);
        }

        boolean isInterface() {
            return (access & Opcodes.ACC_INTERFACE) != 0;
        }
    }

    private record MethodKey(String name, String descriptor) {
    }

    public record InheritanceMetrics(int maximumDepth, double averageDepth) {
    }
}
