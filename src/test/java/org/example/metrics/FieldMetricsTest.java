package org.example.metrics;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FieldMetricsTest {
    @Test
    void countsDeclaredFieldsAndIncludesClassesWithoutFieldsInAverage() {
        var collector = new MetricsCollector();
        var parent = type("Parent", "java/lang/Object", Opcodes.ACC_ABSTRACT);
        parent.visitField(Opcodes.ACC_PRIVATE, "value", "I", null, null).visitEnd();
        parent.visitField(Opcodes.ACC_STATIC, "shared", "I", null, null).visitEnd();

        var child = type("Child", "Parent", 0);
        var contract = type("Contract", "java/lang/Object", Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT);
        contract.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL,
                "CONSTANT", "I", null, 1).visitEnd();

        var record = type("Point", "java/lang/Record", Opcodes.ACC_RECORD | Opcodes.ACC_FINAL);
        record.visitRecordComponent("x", "I", null).visitEnd();
        record.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "x", "I", null, null).visitEnd();

        var enumeration = type("Choice", "java/lang/Enum", Opcodes.ACC_ENUM | Opcodes.ACC_FINAL);
        enumeration.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_ENUM,
                "FIRST", "LChoice;", null, null).visitEnd();
        enumeration.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC,
                "$VALUES", "[LChoice;", null, null).visitEnd();

        for (ClassWriter writer : new ClassWriter[]{parent, child, contract, record, enumeration}) {
            writer.visitEnd();
            new ClassReader(writer.toByteArray()).accept(collector, 0);
        }

        var report = collector.calculateFieldMetrics();
        assertEquals(Map.of("Parent", 2, "Child", 0, "Point", 1, "Choice", 2), report.byClass());
        assertEquals(1.25, report.average());
    }

    private static ClassWriter type(String name, String parent, int access) {
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | access, name, null, parent, null);
        return writer;
    }
}
