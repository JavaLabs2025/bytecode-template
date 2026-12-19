package org.example.metrics;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverrideMetricsTest {
    @Test
    void countsAccessibleOverridesOnceAcrossTheHierarchy() {
        var collector = new MetricsCollector();
        var contract = type("p/Contract", "java/lang/Object", Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT);
        declare(contract, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "run", "()V");
        var alias = type("p/Alias", "java/lang/Object", Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT, "p/Contract");

        var root = type("p/Root", "java/lang/Object", 0);
        declare(root, Opcodes.ACC_PROTECTED | Opcodes.ACC_NATIVE, "work", "()V");
        var parent = type("p/Parent", "p/Root", 0, "p/Contract");
        declare(parent, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "run", "()V");
        declare(parent, Opcodes.ACC_NATIVE, "packageMethod", "()V");
        declare(parent, Opcodes.ACC_PRIVATE | Opcodes.ACC_NATIVE, "privateMethod", "()V");

        var child = type("p/Child", "p/Parent", 0, "p/Alias");
        declare(child, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_NATIVE, "run", "()V");
        declare(child, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "run", "(I)V");
        declare(child, Opcodes.ACC_NATIVE, "packageMethod", "()V");
        declare(child, Opcodes.ACC_PROTECTED | Opcodes.ACC_NATIVE, "work", "()V");
        var outside = type("q/Outside", "p/Parent", 0);
        declare(outside, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "packageMethod", "()V");
        declare(outside, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "privateMethod", "()V");

        read(collector, child, outside, alias, root, parent, contract);

        var report = collector.calculateOverrideMetrics();
        assertEquals(Map.of("p/Child", 3, "q/Outside", 0, "p/Parent", 1, "p/Root", 0), report.byClass());
        assertEquals(1.0, report.average());
    }

    @Test
    void ignoresBridgeAndSyntheticMethods() {
        var collector = new MetricsCollector();
        var contract = type("Contract", "java/lang/Object", Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT);
        String erased = "(Ljava/lang/Object;)Ljava/lang/Object;";
        String specialized = "(Ljava/lang/String;)Ljava/lang/String;";
        declare(contract, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "convert", erased);
        declare(contract, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "extra", "()V");

        var child = type("Child", "java/lang/Object", 0, "Contract");
        declare(child, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "convertImpl", specialized);
        declare(child, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE | Opcodes.ACC_SYNTHETIC, "extra", "()V");
        var bridge = child.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_BRIDGE, "convert", erased, null, null);
        bridge.visitCode();
        bridge.visitVarInsn(Opcodes.ALOAD, 0);
        bridge.visitVarInsn(Opcodes.ALOAD, 1);
        bridge.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String");
        bridge.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "Child", "convertImpl", specialized, false);
        bridge.visitInsn(Opcodes.ARETURN);
        bridge.visitMaxs(2, 2);
        bridge.visitEnd();

        read(collector, child, contract);

        var report = collector.calculateOverrideMetrics();
        assertEquals(Map.of("Child", 0), report.byClass());
        assertEquals(0.0, report.average());
        assertEquals(1, collector.calculateAbcMetrics().byClass().get("Child").branches());
    }

    @Test
    void countsOnlyDeclaredOverridesOfMethodsInTheArchive() {
        var collector = new MetricsCollector();
        var parent = type("Parent", "java/lang/Object", 0);
        declare(parent, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "run", "()V");
        declare(parent, Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_NATIVE, "log", "()V");

        var child = type("Child", "Parent", 0);
        declare(child, Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "run", "()V");
        declare(child, Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_NATIVE, "log", "()V");
        var inheritor = type("Inheritor", "Parent", 0);

        read(collector, child, inheritor);
        assertEquals(Map.of("Child", 0, "Inheritor", 0), collector.calculateOverrideMetrics().byClass());

        read(collector, parent);
        var report = collector.calculateOverrideMetrics();
        assertEquals(Map.of("Parent", 0, "Child", 1, "Inheritor", 0), report.byClass());
        assertEquals(1.0 / 3, report.average());
    }

    private static ClassWriter type(String name, String parent, int access, String... interfaces) {
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | access, name, null, parent, interfaces);
        return writer;
    }

    private static void declare(ClassWriter writer, int access, String name, String descriptor) {
        writer.visitMethod(access, name, descriptor, null, null).visitEnd();
    }

    private static void read(MetricsCollector collector, ClassWriter... writers) {
        for (ClassWriter writer : writers) {
            writer.visitEnd();
            new ClassReader(writer.toByteArray()).accept(collector, 0);
        }
    }
}
