package org.example;

import org.example.metrics.MetricsCollector;
import org.example.visitor.ClassPrinter;
import org.objectweb.asm.ClassReader;

import java.io.IOException;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class Example {

    public static void main(String[] args) throws IOException {
//        var printer = new ByteCodePrinter();
//        printer.printBubbleSortBytecode();
        var metricsCollector = new MetricsCollector(new ClassPrinter());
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
    }
}
