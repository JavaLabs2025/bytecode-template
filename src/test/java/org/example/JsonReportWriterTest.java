package org.example;

import com.google.gson.JsonParser;
import org.example.metrics.MetricsCollector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class JsonReportWriterTest {
    @Test
    void writesProjectAndClassMetrics(@TempDir Path directory) throws IOException {
        var collector = new MetricsCollector();
        collector.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "Parent", null, "java/lang/Object", null);
        collector.visitField(Opcodes.ACC_STATIC, "counter", "I", null, null);
        collector.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_NATIVE, "run", "()V", null, null).visitEnd();
        collector.visitEnd();

        String childName = "Child\"Ж";
        collector.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, childName, null, "Parent", null);
        var method = collector.visitMethod(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        method.visitMethodInsn(Opcodes.INVOKESTATIC, childName, "helper", "()V", false);
        method.visitEnd();
        collector.visitEnd();

        collector.visit(Opcodes.V17, Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT,
                "Contract", null, "java/lang/Object", null);
        collector.visitEnd();

        Path archive = Path.of("fixtures", "sample archive.jar");
        Path destination = directory.resolve("reports").resolve("metrics.json");
        JsonReportWriter.write(destination, archive, collector.calculateInheritanceReport(), collector.calculateAbcMetrics(),
                collector.calculateOverrideMetrics(), collector.calculateFieldMetrics());

        var report = JsonParser.parseString(Files.readString(destination)).getAsJsonObject();
        assertEquals(archive.toString(), report.get("archive").getAsString());
        var project = report.getAsJsonObject("project");
        assertEquals(1, project.get("maximumInheritanceDepth").getAsInt());
        assertEquals(0.5, project.get("averageInheritanceDepth").getAsDouble());
        assertEquals(0.5, project.get("averageOverriddenMethods").getAsDouble());
        assertEquals(0.5, project.get("averageDeclaredFields").getAsDouble());
        assertEquals(1.0, project.getAsJsonObject("abc").get("value").getAsDouble());

        var classes = report.getAsJsonObject("classes");
        var child = classes.getAsJsonObject(childName);
        assertEquals(1, child.get("inheritanceDepth").getAsInt());
        assertEquals(0, child.get("declaredFields").getAsInt());
        assertEquals(1, child.get("overriddenMethods").getAsInt());
        assertEquals(1, child.getAsJsonObject("abc").get("branches").getAsInt());
        assertFalse(classes.getAsJsonObject("Contract").has("inheritanceDepth"));
    }
}
