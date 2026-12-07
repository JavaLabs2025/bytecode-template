package org.example.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JarClassScannerTest {
    @TempDir
    Path tempDir;

    @Test
    void readsMetadataWithoutLoadingClassesAndSkipsMetadataEntries() throws IOException {
        Path jar = tempDir.resolve("example.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "demo/Leaf.class", leafClass());
            addEntry(output, "module-info.class", new byte[]{1, 2, 3});
            addEntry(output, "demo/package-info.class", new byte[]{1, 2, 3});
            addEntry(output, "notes.txt", new byte[]{1, 2, 3});
        }

        List<ClassInfo> classes = new JarClassScanner().scan(jar);

        assertEquals(1, classes.size());
        ClassInfo leaf = classes.get(0);
        assertEquals("demo/Leaf", leaf.name());
        assertEquals("missing/Base", leaf.superName());
        assertEquals(List.of("missing/Marker"), leaf.interfaces());
        assertEquals(2, leaf.fieldCount());
        assertTrue(leaf.methods().contains(new MethodInfo("compute", "(I)I", Opcodes.ACC_PUBLIC)));
    }

    @Test
    void rejectsInvalidJar() throws IOException {
        Path jar = tempDir.resolve("broken.jar");
        Files.writeString(jar, "not a jar");

        assertThrows(IOException.class, () -> new JarClassScanner().scan(jar));
    }

    @Test
    void identifiesCorruptClassEntry() throws IOException {
        Path jar = tempDir.resolve("corrupt-class.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "demo/Broken.class", new byte[]{1, 2, 3});
        }

        IOException failure = assertThrows(IOException.class, () -> new JarClassScanner().scan(jar));
        assertTrue(failure.getMessage().contains("demo/Broken.class"));
    }

    private static void addEntry(JarOutputStream output, String name, byte[] contents) throws IOException {
        output.putNextEntry(new JarEntry(name));
        output.write(contents);
        output.closeEntry();
    }

    private static byte[] leafClass() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "demo/Leaf", null,
                "missing/Base", new String[]{"missing/Marker"});
        writer.visitField(Opcodes.ACC_PRIVATE, "value", "I", null, null).visitEnd();
        writer.visitField(Opcodes.ACC_SYNTHETIC, "generated", "I", null, null).visitEnd();
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "compute", "(I)I", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ILOAD, 1);
        method.visitInsn(Opcodes.IRETURN);
        method.visitMaxs(1, 2);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }
}
