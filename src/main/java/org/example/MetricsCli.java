package org.example;

import org.example.metrics.AbcCollector.AbcMetrics;
import org.example.metrics.MetricsCollector;
import org.example.metrics.MetricsCollector.InheritanceReport;
import org.objectweb.asm.ClassReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.jar.JarFile;

public final class MetricsCli {
    private static final Path DEFAULT_REPORT = Path.of("build", "reports", "metrics.json");
    private static final String USAGE = "Usage: bytecode-template <input.jar> [output.json]";

    private MetricsCli() {
    }

    public static void main(String[] args) {
        int status = run(args);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            System.out.println(USAGE);
            System.out.println("Default report: " + DEFAULT_REPORT);
            return 0;
        }
        if (args.length < 1 || args.length > 2) {
            System.err.println(USAGE);
            return 2;
        }

        Path archive;
        Path reportPath;
        try {
            archive = Path.of(args[0]);
            reportPath = args.length == 2 ? Path.of(args[1]) : DEFAULT_REPORT;
        } catch (InvalidPathException e) {
            System.err.println(e.getMessage());
            return 2;
        }

        MetricsCollector collector;
        InheritanceReport inheritance;
        try {
            collector = readArchive(archive);
            inheritance = collector.calculateInheritanceReport();
        } catch (IOException | IllegalArgumentException e) {
            System.err.printf("Could not analyze %s: %s%n", archive, e.getMessage());
            return 1;
        }

        var abc = collector.calculateAbcMetrics();
        var overrides = collector.calculateOverrideMetrics();
        var fields = collector.calculateFieldMetrics();
        try {
            if (Files.isDirectory(reportPath)) {
                throw new IOException("Output path is a directory");
            }
            if (Files.exists(reportPath) && Files.isSameFile(archive, reportPath)) {
                throw new IOException("Output path points to the input archive");
            }
            JsonReportWriter.write(reportPath, archive, inheritance, abc, overrides, fields);
        } catch (IOException e) {
            System.err.printf("Could not write JSON report to %s: %s%n", reportPath, e.getMessage());
            return 1;
        }

        System.out.println("JSON report written to " + reportPath);
        System.out.println();

        System.out.println("Maximum inheritance depth: " + inheritance.project().maximumDepth());
        System.out.println("Average inheritance depth: " + inheritance.project().averageDepth());
        System.out.println();

        abc.byClass().forEach(MetricsCli::printAbc);
        printAbc("Project", abc.project());
        System.out.println();

        overrides.byClass().forEach((name, count) -> System.out.printf("%s overridden methods: %d%n", name, count));
        System.out.printf("Average overridden methods: %.3f%n", overrides.average());
        System.out.println();

        fields.byClass().forEach((name, count) -> System.out.printf("%s declared fields: %d%n", name, count));
        System.out.printf("Average declared fields: %.3f%n", fields.average());
        return 0;
    }

    private static MetricsCollector readArchive(Path archive) throws IOException {
        var collector = new MetricsCollector();
        try (var jar = new JarFile(archive.toFile())) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                String name = entry.getName();
                if (name.endsWith(".class") && !name.startsWith("META-INF/versions/")) {
                    try (var input = jar.getInputStream(entry)) {
                        new ClassReader(input).accept(collector, 0);
                    } catch (IllegalArgumentException | IndexOutOfBoundsException | NegativeArraySizeException e) {
                        throw new IOException("Invalid class file " + name + ": " + e.getMessage(), e);
                    }
                }
            }
        }
        return collector;
    }

    private static void printAbc(String name, AbcMetrics abc) {
        System.out.printf("%s ABC: A=%d, B=%d, C=%d, value=%.3f%n",
                name, abc.assignments(), abc.branches(), abc.conditions(), abc.value());
    }
}
