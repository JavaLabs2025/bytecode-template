package org.example;

import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.MetricsCollector;
import org.example.visitor.ClassPrinter;
import org.objectweb.asm.ClassReader;

import java.io.IOException;
import java.util.Enumeration;
import java.util.Locale;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class Example {

    public static void main(String[] args) throws IOException {
//        var printer = new ByteCodePrinter();
//        printer.printBubbleSortBytecode();
//        var metricsCollector = new MetricsCollector(new ClassPrinter());
        var metricsCollector = new MetricsCollector();
        try (JarFile sampleJar = new JarFile("src/main/resources/sample.jar")) {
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

        var inheritance = metricsCollector.calculateInheritanceMetrics();
        System.out.println("Maximum inheritance depth: " + inheritance.maximumDepth());
        System.out.println("Average inheritance depth: " + inheritance.averageDepth());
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
    }

    private static void printAbc(String name, AbcMetrics abc) {
        System.out.printf("%s ABC: A=%d, B=%d, C=%d, value=%.3f%n",
                name, abc.assignments(), abc.branches(), abc.conditions(), abc.value());
    }

    private static void printOverrides(String name, int count) {
        System.out.printf("%s overridden methods: %d%n", name, count);
    }
}
