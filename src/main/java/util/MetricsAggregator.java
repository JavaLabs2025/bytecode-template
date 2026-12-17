package util;

import org.objectweb.asm.Opcodes;

import java.util.*;

public class MetricsAggregator {
    private MetricsAggregator() {}

    public static ProjectMetrics aggregate(Map<String, ClassData> classes) {

        Map<String, Integer> depthMemo = new HashMap<>();
        Map<String, Integer> depthByClass = new HashMap<>();

        // 2. Множества методов предков для переопределений
        //    ключ класса -> Set<"name+descriptor"> его «пригодных» методов
        Map<String, Set<String>> ownMethods = new HashMap<>();
        for (ClassData cd : classes.values()) {
            ownMethods.put(cd.name(), collectMethodKeys(cd, true));
        }

        List<ClassMetrics> classMetrics = new ArrayList<>();
        int maxDepth = 0;
        long sumDepth = 0;
        long sumFields = 0;
        long sumOverridden = 0;
        int classCount = 0;

        int totalA = 0, totalB = 0, totalC = 0;

        for (ClassData cd : classes.values()) {
            boolean isInterface = (cd.access() & Opcodes.ACC_INTERFACE) != 0;
            boolean isModule = (cd.access() & Opcodes.ACC_MODULE) != 0;
            if (isModule) continue;


            int a = cd.a(), b = cd.b(), c = cd.c();
            double abc = Math.sqrt((double) a * a + (double) b * b + (double) c * c);
            totalA += a; totalB += b; totalC += c;

            if (isInterface) {
                classMetrics.add(new ClassMetrics(
                        cd.name(), true, cd.superName(), 0,
                        a, b, c, abc, 0, 0));
                continue;
            }

            classCount++;
            int depth = depthOf(cd.name(), classes, depthMemo, new HashSet<>());
            depthByClass.put(cd.name(), depth);
            if (depth > maxDepth) maxDepth = depth;
            sumDepth += depth;
            sumFields += cd.fieldCount();

            int overridden = countOverridden(cd, classes, ownMethods);
            sumOverridden += overridden;

            classMetrics.add(new ClassMetrics(
                    cd.name(), false, cd.superName(), depth,
                    a, b, c, abc, overridden, cd.fieldCount()));
        }

        double avgDepth = classCount == 0 ? 0.0 : (double) sumDepth / classCount;
        double avgOverridden = classCount == 0 ? 0.0 : (double) sumOverridden / classCount;
        double avgFields = classCount == 0 ? 0.0 : (double) sumFields / classCount;
        double totalAbc = Math.sqrt((double) totalA * totalA
                + (double) totalB * totalB
                + (double) totalC * totalC);

        classMetrics.sort(Comparator.comparing(ClassMetrics::name));

        return new ProjectMetrics(
                classCount, maxDepth, avgDepth,
                totalA, totalB, totalC, totalAbc,
                avgOverridden, avgFields,
                classMetrics);
    }


    private static int depthOf(String name, Map<String, ClassData> classes,
                               Map<String, Integer> memo, Set<String> visiting) {
        Integer cached = memo.get(name);
        if (cached != null) return cached;

        ClassData cd = classes.get(name);
        if (cd == null) return 0;
        if ((cd.access() & Opcodes.ACC_INTERFACE) != 0) return 0;
        if ((cd.access() & Opcodes.ACC_MODULE) != 0) return 0;

        String sup = cd.superName();
        if (sup == null || !classes.containsKey(sup)) {
            memo.put(name, 0);
            return 0;
        }
        if (!visiting.add(name)) { // защита от рекурсии
            memo.put(name, 0);
            return 0;
        }
        int d = 1 + depthOf(sup, classes, memo, visiting);
        visiting.remove(name);
        memo.put(name, d);
        return d;
    }

    /**
     * Ключи методов для сравнения «переопределён ли».
     * @param own true — фильтруем методы, которые могут переопределять
     *            (не конструкторы, не static/private/synthetic/bridge).
     *            false — берём все методы (для интерфейсов: там default-методы
     *            не static/private, конструкторов нет).
     */
    private static Set<String> collectMethodKeys(ClassData cd, boolean own) {
        Set<String> keys = new HashSet<>();
        for (MethodData m : cd.methods()) {
            if (own) {
                if (m.name().equals("<init>") || m.name().equals("<clinit>")) continue;
                int acc = m.access();
                if ((acc & Opcodes.ACC_STATIC) != 0) continue;
                if ((acc & Opcodes.ACC_PRIVATE) != 0) continue;
                if ((acc & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0) continue;
            }
            keys.add(m.name() + m.descriptor());
        }
        return keys;
    }

    private static int countOverridden(ClassData cd, Map<String, ClassData> classes,
                                       Map<String, Set<String>> ownMethods) {

        Set<String> ancestorMethods = new HashSet<>();
        Set<String> visited = new HashSet<>();
        collectAncestors(cd, classes, ownMethods, ancestorMethods, visited);

        // Считаем, сколько методов самого класса есть у предков
        int count = 0;
        for (MethodData m : cd.methods()) {
            if (m.name().equals("<init>") || m.name().equals("<clinit>")) continue;
            int acc = m.access();
            if ((acc & Opcodes.ACC_STATIC) != 0) continue;
            if ((acc & Opcodes.ACC_PRIVATE) != 0) continue;
            if ((acc & (Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0) continue;

            String key = m.name() + m.descriptor();
            if (ancestorMethods.contains(key)) count++;
        }
        return count;
    }

    private static void collectAncestors(ClassData cd,
                                         Map<String, ClassData> classes,
                                         Map<String, Set<String>> ownMethods,
                                         Set<String> out,
                                         Set<String> visited) {

        String sup = cd.superName();
        while (sup != null && classes.containsKey(sup) && visited.add(sup)) {
            out.addAll(ownMethods.getOrDefault(sup, Set.of()));
            ClassData supCd = classes.get(sup);
            // интерфейсы родителя
            if (supCd.interfaces() != null) {
                for (String itf : supCd.interfaces()) {
                    collectInterface(itf, classes, ownMethods, out, visited);
                }
            }
            sup = supCd.superName();
        }
        // интерфейсы самого класса
        if (cd.interfaces() != null) {
            for (String itf : cd.interfaces()) {
                collectInterface(itf, classes, ownMethods, out, visited);
            }
        }
    }

    private static void collectInterface(String itf,
                                         Map<String, ClassData> classes,
                                         Map<String, Set<String>> ownMethods,
                                         Set<String> out,
                                         Set<String> visited) {
        if (itf == null || !classes.containsKey(itf)) return;
        if (!visited.add(itf)) return;
        out.addAll(ownMethods.getOrDefault(itf, Set.of()));
        ClassData itfCd = classes.get(itf);
        if (itfCd.interfaces() != null) {
            for (String parentItf : itfCd.interfaces()) {
                collectInterface(parentItf, classes, ownMethods, out, visited);
            }
        }
    }
}
