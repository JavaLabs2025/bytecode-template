package org.example;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class JarAnalyzer {
    public record Abc(long assignments, long branches, long conditions) {
        public double value() {
            return Math.sqrt((double) assignments * assignments
                    + (double) branches * branches + (double) conditions * conditions);
        }

        public Abc plus(Abc other) {
            return new Abc(assignments + other.assignments, branches + other.branches,
                    conditions + other.conditions);
        }
    }

    public record ClassMetrics(String name, int inheritanceDepth, int fieldCount,
                               int overriddenMethods, Abc abc) {
    }

    public record Report(int classCount, int maxInheritanceDepth, double averageInheritanceDepth,
                         double averageOverriddenMethods, double averageFields, Abc abc,
                         List<ClassMetrics> classes) {
    }

    public Report analyze(Path jarPath) throws IOException {
        Map<String, ClassNode> classes = new HashMap<>();
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().endsWith(".class")
                        || entry.getName().startsWith("META-INF/versions/")) {
                    continue;
                }
                try (var input = jar.getInputStream(entry)) {
                    ClassNode node = new ClassNode();
                    new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    if (!node.name.equals("module-info") && !node.name.endsWith("/module-info")
                            && !node.name.equals("package-info") && !node.name.endsWith("/package-info")) {
                        classes.put(node.name, node);
                    }
                } catch (RuntimeException e) {
                    throw new IOException("Не удалось прочитать " + entry.getName(), e);
                }
            }
        }

        List<ClassMetrics> metrics = new ArrayList<>();
        Map<String, Integer> depths = new HashMap<>();
        Abc totalAbc = new Abc(0, 0, 0);
        long depthSum = 0;
        long overriddenSum = 0;
        long fieldSum = 0;
        int maxDepth = 0;

        for (ClassNode node : classes.values()) {
            if ((node.access & Opcodes.ACC_INTERFACE) != 0) {
                totalAbc = totalAbc.plus(countAbc(node));
                continue;
            }
            int depth = depth(node, classes, depths, new HashSet<>());
            int overridden = countOverrides(node, classes);
            Abc abc = countAbc(node);
            metrics.add(new ClassMetrics(node.name.replace('/', '.'), depth,
                    node.fields.size(), overridden, abc));
            maxDepth = Math.max(maxDepth, depth);
            depthSum += depth;
            overriddenSum += overridden;
            fieldSum += node.fields.size();
            totalAbc = totalAbc.plus(abc);
        }
        metrics.sort(Comparator.comparing(ClassMetrics::name));
        int count = metrics.size();
        return new Report(count, maxDepth, average(depthSum, count),
                average(overriddenSum, count), average(fieldSum, count), totalAbc, metrics);
    }

    private static double average(long sum, int count) {
        return count == 0 ? 0 : (double) sum / count;
    }

    private static int depth(ClassNode node, Map<String, ClassNode> classes,
                             Map<String, Integer> cache, Set<String> visiting) throws IOException {
        Integer known = cache.get(node.name);
        if (known != null) {
            return known;
        }
        if (!visiting.add(node.name)) {
            throw new IOException("Цикл наследования: " + node.name);
        }
        ClassNode parent = classes.get(node.superName);
        int result = parent == null ? 0 : 1 + depth(parent, classes, cache, visiting);
        visiting.remove(node.name);
        cache.put(node.name, result);
        return result;
    }

    private static int countOverrides(ClassNode node, Map<String, ClassNode> classes) {
        List<ClassNode> ancestors = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        collectAncestors(node, classes, visited, ancestors);
        int count = 0;
        for (MethodNode method : node.methods) {
            if (!overridable(method)) {
                continue;
            }
            for (ClassNode ancestor : ancestors) {
                if (declaresMatchingMethod(method, node, ancestor)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static void collectAncestors(ClassNode node, Map<String, ClassNode> classes,
                                         Set<String> visited, List<ClassNode> result) {
        List<String> names = new ArrayList<>(node.interfaces);
        if (node.superName != null) {
            names.add(node.superName);
        }
        for (String name : names) {
            ClassNode ancestor = classes.get(name);
            if (ancestor != null && visited.add(name)) {
                result.add(ancestor);
                collectAncestors(ancestor, classes, visited, result);
            }
        }
    }

    private static boolean declaresMatchingMethod(MethodNode method, ClassNode child, ClassNode ancestor) {
        for (MethodNode candidate : ancestor.methods) {
            if (!overridable(candidate) || (candidate.access & Opcodes.ACC_FINAL) != 0
                    || !candidate.name.equals(method.name)) {
                continue;
            }
            boolean visible = (candidate.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0
                    || packageName(child.name).equals(packageName(ancestor.name));
            if (visible && sameArguments(candidate.desc, method.desc)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameArguments(String first, String second) {
        return first.substring(0, first.indexOf(')') + 1)
                .equals(second.substring(0, second.indexOf(')') + 1));
    }

    private static String packageName(String name) {
        int slash = name.lastIndexOf('/');
        return slash < 0 ? "" : name.substring(0, slash);
    }

    private static boolean overridable(MethodNode method) {
        return !method.name.startsWith("<")
                && (method.access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC
                | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) == 0;
    }

    private static Abc countAbc(ClassNode node) {
        long assignments = 0;
        long branches = 0;
        long conditions = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction : method.instructions) {
                int opcode = instruction.getOpcode();
                if (opcode >= Opcodes.ISTORE && opcode <= Opcodes.ASTORE) {
                    assignments++;
                } else if (opcode >= Opcodes.INVOKEVIRTUAL && opcode <= Opcodes.INVOKEDYNAMIC) {
                    branches++;
                } else if ((opcode >= Opcodes.IFEQ && opcode <= Opcodes.IF_ACMPNE)
                        || opcode == Opcodes.IFNULL || opcode == Opcodes.IFNONNULL
                        || opcode == Opcodes.TABLESWITCH || opcode == Opcodes.LOOKUPSWITCH) {
                    conditions++;
                }
            }
        }
        return new Abc(assignments, branches, conditions);
    }
}
