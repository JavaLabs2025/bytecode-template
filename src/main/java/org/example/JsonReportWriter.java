package org.example;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.AbcCollector.AbcReport;
import org.example.metrics.MetricsCollector.FieldReport;
import org.example.metrics.MetricsCollector.InheritanceReport;
import org.example.metrics.MetricsCollector.OverrideReport;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class JsonReportWriter {
    private JsonReportWriter() {
    }

    static void write(Path destination, Path archive, InheritanceReport inheritance, AbcReport abc,
                      OverrideReport overrides, FieldReport fields) throws IOException {
        var project = new JsonObject();
        project.addProperty("maximumInheritanceDepth", inheritance.project().maximumDepth());
        project.addProperty("averageInheritanceDepth", inheritance.project().averageDepth());
        project.add("abc", abcJson(abc.project()));
        project.addProperty("averageOverriddenMethods", overrides.average());
        project.addProperty("averageDeclaredFields", fields.average());

        var classes = new JsonObject();
        abc.byClass().forEach((name, metrics) -> {
            var classMetrics = new JsonObject();
            classMetrics.add("abc", abcJson(metrics));
            Integer depth = inheritance.byClass().get(name);
            if (depth != null) {
                classMetrics.addProperty("inheritanceDepth", depth);
                classMetrics.addProperty("overriddenMethods", overrides.byClass().get(name));
                classMetrics.addProperty("declaredFields", fields.byClass().get(name));
            }
            classes.add(name, classMetrics);
        });

        var report = new JsonObject();
        report.addProperty("archive", archive.toString());
        report.add("project", project);
        report.add("classes", classes);
        String json = new GsonBuilder().setPrettyPrinting().create().toJson(report);

        Path target = destination.toAbsolutePath();
        Path directory = Files.createDirectories(target.getParent());
        Path temporaryFile = Files.createTempFile(directory, "metrics-", ".tmp");
        try {
            Files.writeString(temporaryFile, json + "\n");
            try {
                Files.move(temporaryFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private static JsonObject abcJson(AbcMetrics metrics) {
        var abc = new JsonObject();
        abc.addProperty("assignments", metrics.assignments());
        abc.addProperty("branches", metrics.branches());
        abc.addProperty("conditions", metrics.conditions());
        abc.addProperty("value", metrics.value());
        return abc;
    }
}
