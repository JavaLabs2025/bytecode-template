package org.example.metrics;

import org.example.metrics.AbcCollector.AbcMetrics;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AbcMetricsTest {
    @Test
    void countsLocalStoresAndIgnoresLoadsIncrementsAndFieldWrites() {
        var collector = new AbcCollector();
        var method = collector.newMethodVisitor(Opcodes.ASM9, null);
        int[] stores = {Opcodes.ISTORE, Opcodes.LSTORE, Opcodes.FSTORE, Opcodes.DSTORE, Opcodes.ASTORE};
        for (int opcode : stores) {
            method.visitVarInsn(opcode, 0);
        }
        method.visitVarInsn(Opcodes.ILOAD, 0);
        method.visitIincInsn(0, 1);
        method.visitFieldInsn(Opcodes.PUTFIELD, "Example", "value", "I");
        method.visitFieldInsn(Opcodes.PUTSTATIC, "Example", "shared", "I");

        assertEquals(new AbcMetrics(5, 0, 0), collector.toMetrics());
    }

    @Test
    void countsAllInvocationInstructions() {
        var collector = new AbcCollector();
        var method = collector.newMethodVisitor(Opcodes.ASM9, null);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "Target", "run", "()V", false);
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "Target", "run", "()V", false);
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, "Target", "<init>", "()V", false);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "Contract", "run", "()V", true);
        var bootstrap = new Handle(Opcodes.H_INVOKESTATIC, "Target", "bootstrap",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;)"
                        + "Ljava/lang/invoke/CallSite;", false);
        method.visitInvokeDynamicInsn("run", "()V", bootstrap);

        assertEquals(new AbcMetrics(0, 5, 0), collector.toMetrics());
    }

    @Test
    void countsConditionalJumpsAndEachSwitchOnce() {
        var collector = new AbcCollector();
        var method = collector.newMethodVisitor(Opcodes.ASM9, null);
        var fallback = new Label();
        int[] conditionals = {
                Opcodes.IFEQ, Opcodes.IFNE, Opcodes.IFLT, Opcodes.IFGE, Opcodes.IFGT, Opcodes.IFLE,
                Opcodes.IF_ICMPEQ, Opcodes.IF_ICMPNE, Opcodes.IF_ICMPLT, Opcodes.IF_ICMPGE,
                Opcodes.IF_ICMPGT, Opcodes.IF_ICMPLE, Opcodes.IF_ACMPEQ, Opcodes.IF_ACMPNE,
                Opcodes.IFNULL, Opcodes.IFNONNULL
        };
        for (int opcode : conditionals) {
            method.visitJumpInsn(opcode, fallback);
        }
        method.visitJumpInsn(Opcodes.GOTO, fallback);
        method.visitTableSwitchInsn(0, 2, fallback, new Label(), new Label(), new Label());
        method.visitLookupSwitchInsn(fallback, new int[]{10, 20}, new Label[]{new Label(), new Label()});

        assertEquals(new AbcMetrics(0, 0, 18), collector.toMetrics());
    }

    @Test
    void calculatesClassAndProjectAbcIncludingInitializers() {
        var initialized = type("Initialized", 0);
        var constructor = initialized.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(1, 1);
        constructor.visitEnd();

        var initializer = initialized.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        initializer.visitCode();
        initializer.visitInsn(Opcodes.ICONST_0);
        initializer.visitVarInsn(Opcodes.ISTORE, 0);
        initializer.visitInsn(Opcodes.RETURN);
        initializer.visitMaxs(1, 1);
        initializer.visitEnd();

        var conditional = type("Conditional", Opcodes.ACC_ABSTRACT);
        conditional.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "run", "()V", null, null).visitEnd();
        conditional.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "nativeRun", "()V", null, null).visitEnd();
        var check = conditional.visitMethod(Opcodes.ACC_STATIC, "check", "(I)V", null, null);
        var end = new Label();
        check.visitCode();
        check.visitVarInsn(Opcodes.ILOAD, 0);
        check.visitJumpInsn(Opcodes.IFEQ, end);
        check.visitIincInsn(0, 1);
        check.visitLabel(end);
        check.visitInsn(Opcodes.RETURN);
        check.visitMaxs(1, 1);
        check.visitEnd();

        var collector = new MetricsCollector();
        for (ClassWriter writer : new ClassWriter[]{initialized, conditional}) {
            writer.visitEnd();
            new ClassReader(writer.toByteArray()).accept(collector, 0);
        }

        var report = collector.calculateAbcMetrics();
        assertEquals(Map.of("Initialized", new AbcMetrics(1, 1, 0), "Conditional", new AbcMetrics(0, 0, 1)),
                report.byClass());
        assertEquals(Math.sqrt(2), report.byClass().get("Initialized").value(), 1e-12);
        assertEquals(1.0, report.byClass().get("Conditional").value(), 1e-12);
        assertEquals(new AbcMetrics(1, 1, 1), report.project());
        assertEquals(Math.sqrt(3), report.project().value(), 1e-12);
    }

    private static ClassWriter type(String name, int access) {
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | access, name, null, "java/lang/Object", null);
        return writer;
    }
}
