package org.example.metrics;

import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.AbcCollector.AbcReport;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class MetricsCollector extends ClassVisitor {
    private static final int EXCLUDED_METHOD_FLAGS =
            Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE;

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
    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        if (currentClass != null) {
            currentClass.fieldCount++;
        }
        return super.visitField(access, name, descriptor, signature, value);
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

    public InheritanceReport calculateInheritanceReport() {
        var byClass = new TreeMap<String, Integer>();
        int maximumDepth = 0;
        long totalDepth = 0;

        for (ClassInfo classInfo : classes.values()) {
            if (classInfo.isInterface()) {
                continue;
            }

            int depth = inheritanceDepth(classInfo);
            byClass.put(classInfo.name, depth);
            maximumDepth = Math.max(maximumDepth, depth);
            totalDepth += depth;
        }

        double averageDepth = byClass.isEmpty() ? 0 : (double) totalDepth / byClass.size();
        var project = new InheritanceMetrics(maximumDepth, averageDepth);
        return new InheritanceReport(Collections.unmodifiableMap(byClass), project);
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

    public OverrideReport calculateOverrideMetrics() {
        var byClass = new TreeMap<String, Integer>();
        for (ClassInfo classInfo : classes.values()) {
            if (!classInfo.isInterface()) {
                byClass.put(classInfo.name, countOverrides(classInfo));
            }
        }

        double average = byClass.values().stream().mapToInt(Integer::intValue).average().orElse(0);
        return new OverrideReport(Collections.unmodifiableMap(byClass), average);
    }

    public FieldReport calculateFieldMetrics() {
        var byClass = new TreeMap<String, Integer>();
        for (ClassInfo classInfo : classes.values()) {
            if (!classInfo.isInterface()) {
                byClass.put(classInfo.name, classInfo.fieldCount);
            }
        }

        double average = byClass.values().stream().mapToInt(Integer::intValue).average().orElse(0);
        return new FieldReport(Collections.unmodifiableMap(byClass), average);
    }

    private int countOverrides(ClassInfo classInfo) {
        Set<MethodKey> ancestorMethods = overridableAncestorMethods(classInfo);
        return (int) classInfo.declaredMethods.entrySet().stream()
                .filter(entry -> isCountableMethod(entry.getKey(), entry.getValue()))
                .map(Map.Entry::getKey)
                .filter(ancestorMethods::contains)
                .count();
    }

    private Set<MethodKey> overridableAncestorMethods(ClassInfo classInfo) {
        Set<MethodKey> methods = new HashSet<>();
        Set<String> visited = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>();

        visited.add(classInfo.name);
        addParents(classInfo, pending);
        String childPackage = packageName(classInfo.name);

        while (!pending.isEmpty()) {
            ClassInfo ancestor = classes.get(pending.removeFirst());
            if (ancestor == null || !visited.add(ancestor.name)) {
                continue;
            }

            boolean samePackage = childPackage.equals(packageName(ancestor.name));
            ancestor.declaredMethods.entrySet().stream()
                    .filter(entry -> canBeOverridden(entry.getKey(), entry.getValue(), samePackage))
                    .map(Map.Entry::getKey)
                    .forEach(methods::add);
            addParents(ancestor, pending);
        }
        return methods;
    }

    private static void addParents(ClassInfo classInfo, Deque<String> pending) {
        if (!classInfo.isInterface() && classInfo.superName != null) {
            pending.addLast(classInfo.superName);
        }
        pending.addAll(classInfo.interfaces);
    }

    private static String packageName(String className) {
        return className.substring(0, className.lastIndexOf('/') + 1);
    }

    private static boolean canBeOverridden(MethodKey method, int access, boolean samePackage) {
        return isCountableMethod(method, access) && (access & Opcodes.ACC_FINAL) == 0
                && (samePackage || (access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0);
    }

    private static boolean isCountableMethod(MethodKey method, int access) {
        return !method.name().startsWith("<") && (access & EXCLUDED_METHOD_FLAGS) == 0;
    }

    private static final class ClassInfo {
        private final String name;
        private final String superName;
        private final int access;
        private final List<String> interfaces;
        private final Map<MethodKey, Integer> declaredMethods = new HashMap<>();
        private AbcMetrics abc;
        private int fieldCount;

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

    public record InheritanceReport(Map<String, Integer> byClass, InheritanceMetrics project) {
    }

    public record OverrideReport(Map<String, Integer> byClass, double average) {
    }

    public record FieldReport(Map<String, Integer> byClass, double average) {
    }
}
