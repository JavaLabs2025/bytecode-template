package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JarAnalyzerTest {
    @TempDir
    Path directory;

    @Test
    void calculatesInheritanceOverridesAndAbc() throws IOException {
        Path jar = directory.resolve("example.jar");
        try (JarOutputStream output = new JarOutputStream(java.nio.file.Files.newOutputStream(jar))) {
            add(output, "I.class", interfaceClass());
            add(output, "Base.class", baseClass());
            add(output, "Child.class", childClass());
            add(output, "package-info.class", emptyClass("package-info", "java/lang/Object"));
        }

        JarAnalyzer.Report report = new JarAnalyzer().analyze(jar);
        assertEquals(2, report.classCount());
        assertEquals(1, report.maxInheritanceDepth());
        assertEquals(0.5, report.averageInheritanceDepth());
        assertEquals(1.0, report.averageOverriddenMethods());
        assertEquals(0.5, report.averageFields());
        assertEquals(new JarAnalyzer.Abc(1, 1, 2), report.abc());
        assertEquals(2, report.classes().get(1).overriddenMethods());
        assertTrue(AnalyzerCli.toJson(report).contains("\"name\": \"Child\""));
    }

    private static void add(JarOutputStream output, String name, byte[] bytes) throws IOException {
        output.putNextEntry(new JarEntry(name));
        output.write(bytes);
        output.closeEntry();
    }

    private static byte[] interfaceClass() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT,
                "I", null, "java/lang/Object", null);
        writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "run", "()V", null, null).visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] baseClass() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "Base", null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE, "field", "I", null, null).visitEnd();
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "work", "()V", null, null);
        method.visitCode();
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 1);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] childClass() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "Child", null, "Base", new String[]{"I"});
        MethodVisitor work = writer.visitMethod(Opcodes.ACC_PUBLIC, "work", "()V", null, null);
        work.visitCode();
        work.visitInsn(Opcodes.RETURN);
        work.visitMaxs(0, 1);
        work.visitEnd();
        MethodVisitor run = writer.visitMethod(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        run.visitCode();
        run.visitInsn(Opcodes.ICONST_0);
        run.visitVarInsn(Opcodes.ISTORE, 1);
        run.visitIincInsn(1, 1);
        org.objectweb.asm.Label end = new org.objectweb.asm.Label();
        run.visitVarInsn(Opcodes.ILOAD, 1);
        run.visitJumpInsn(Opcodes.IFEQ, end);
        run.visitVarInsn(Opcodes.ALOAD, 0);
        run.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "Base", "work", "()V", false);
        run.visitInsn(Opcodes.ICONST_0);
        run.visitTableSwitchInsn(0, 0, end, end);
        run.visitLabel(end);
        run.visitInsn(Opcodes.RETURN);
        run.visitMaxs(1, 2);
        run.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] emptyClass(String name, String parent) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, name, null, parent, null);
        writer.visitEnd();
        return writer.toByteArray();
    }
}
