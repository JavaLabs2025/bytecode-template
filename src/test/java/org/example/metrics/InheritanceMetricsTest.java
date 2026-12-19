package org.example.metrics;

import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.MetricsCollector.InheritanceMetrics;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InheritanceMetricsTest {
    @Test
    void calculatesMaximumAndAverageDepthWithinArchive() {
        var collector = new MetricsCollector();
        visitType(collector, "Leaf", "Middle", 0);
        visitType(collector, "AnotherChild", "Root", 0);
        visitType(collector, "Middle", "Root", Opcodes.ACC_ABSTRACT);
        visitType(collector, "Root", "external/Base", 0, "Contract");
        visitType(collector, "Unrelated", "java/lang/Object", 0);
        visitType(collector, "Contract", "java/lang/Object", Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT);

        var report = collector.calculateInheritanceReport();
        assertEquals(Map.of("Root", 0, "Middle", 1, "Leaf", 2, "AnotherChild", 1, "Unrelated", 0), report.byClass());
        assertEquals(new InheritanceMetrics(2, 0.8), report.project());
    }

    @Test
    void ignoresDescriptorsAndUsesZeroForAggregatesWithoutClasses() {
        var collector = new MetricsCollector();
        int interfaceAccess = Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT;
        visitType(collector, "Contract", "java/lang/Object", interfaceAccess);
        visitType(collector, "p/package-info", "java/lang/Object", interfaceAccess | Opcodes.ACC_SYNTHETIC);
        visitType(collector, "module-info", null, Opcodes.ACC_MODULE);

        var inheritance = collector.calculateInheritanceReport();
        assertEquals(Map.of(), inheritance.byClass());
        assertEquals(new InheritanceMetrics(0, 0), inheritance.project());

        var abc = collector.calculateAbcMetrics();
        var zeroAbc = new AbcMetrics(0, 0, 0);
        assertEquals(Map.of("Contract", zeroAbc), abc.byClass());
        assertEquals(zeroAbc, abc.project());

        var overrides = collector.calculateOverrideMetrics();
        assertEquals(Map.of(), overrides.byClass());
        assertEquals(0.0, overrides.average());

        var fields = collector.calculateFieldMetrics();
        assertEquals(Map.of(), fields.byClass());
        assertEquals(0.0, fields.average());
    }

    private static void visitType(MetricsCollector collector, String name, String parent, int access,
                                  String... interfaces) {
        collector.visit(Opcodes.V17, access, name, null, parent, interfaces);
        collector.visitEnd();
    }
}
