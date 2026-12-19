package org.example;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.MetricsCollector;
import org.objectweb.asm.ClassReader;

public class Example {

    public static void main(String[] args) throws IOException {
//        var printer = new ByteCodePrinter();
//        printer.printBubbleSortBytecode();
//        var metricsCollector = new MetricsCollector(new ClassPrinter());
        var metricsCollector = new MetricsCollector();
        Path archive = Path.of("src", "main", "resources", "sample.jar");
        try (JarFile sampleJar = new JarFile(archive.toFile())) {
            Enumeration<JarEntry> enumeration = sampleJar.entries();

            while (enumeration.hasMoreElements()) {
                JarEntry entry = enumeration.nextElement();
                String path = entry.getName();

                if (path.endsWith(".class") && !path.startsWith("META-INF/versions/")) {
                    try (var input = sampleJar.getInputStream(entry)) {
                        ClassReader cr = new ClassReader(input);
                        cr.accept(metricsCollector, 0);
                    }
                }
            }
        }

        var inheritance = metricsCollector.calculateInheritanceReport();
        System.out.println("Maximum inheritance depth: " + inheritance.project().maximumDepth());
        System.out.println("Average inheritance depth: " + inheritance.project().averageDepth());
        System.out.println();

        var abc = metricsCollector.calculateAbcMetrics();
        abc.byClass().forEach(Example::printAbc);
        printAbc("Project", abc.project());
        System.out.println();

        var overrides = metricsCollector.calculateOverrideMetrics();
        overrides.byClass().forEach(Example::printOverrides);
        System.out.printf("Average overridden methods: %.3f%n", overrides.average());
        System.out.println();

        var fields = metricsCollector.calculateFieldMetrics();
        fields.byClass().forEach((name, count) -> System.out.printf("%s declared fields: %d%n", name, count));
        System.out.printf("Average declared fields: %.3f%n", fields.average());

        Path reportPath = Path.of("build", "reports", "metrics.json");
        try {
            JsonReportWriter.write(reportPath, archive, inheritance, abc, overrides, fields);
        } catch (IOException e) {
            System.err.printf("Could not write JSON report to %s: %s%n", reportPath, e.getMessage());
            System.exit(1);
            return;
        }
        System.out.println("JSON report written to " + reportPath);
    }

    private static void printAbc(String name, AbcMetrics abc) {
        System.out.printf("%s ABC: A=%d, B=%d, C=%d, value=%.3f%n",
                name, abc.assignments(), abc.branches(), abc.conditions(), abc.value());
    }

    private static void printOverrides(String name, int count) {
        System.out.printf("%s overridden methods: %d%n", name, count);
    }
}
