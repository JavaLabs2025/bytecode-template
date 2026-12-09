package org.example;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class AnalyzerCli {
    public static void main(String[] args) {
        if (args.length != 0 && args.length != 2) {
            System.err.println("Использование: analyzer [<входной.jar> <отчёт.json>]");
            System.exit(2);
        }
        try {
            Path input;
            Path output;
            if (args.length == 0) {
                input = Path.of("src/main/resources/sample.jar");
                output = Path.of("build/reports/sample.json");
                Files.createDirectories(output.getParent());
                System.out.println("Анализ примера " + input);
            } else {
                input = Path.of(args[0]);
                output = Path.of(args[1]);
            }
            if (input.toAbsolutePath().normalize().equals(output.toAbsolutePath().normalize())) {
                throw new IOException("Путь отчёта совпадает с входным JAR");
            }
            JarAnalyzer.Report report = new JarAnalyzer().analyze(input);
            Files.writeString(output, toJson(report), StandardCharsets.UTF_8);
            System.out.printf("Классов: %d%nМаксимальная глубина: %d%nСредняя глубина: %.3f%n"
                            + "Среднее число переопределённых методов: %.3f%nСреднее число полей: %.3f%n"
                            + "ABC: A=%d, B=%d, C=%d, значение=%.3f%nОтчёт: %s%n",
                    report.classCount(), report.maxInheritanceDepth(), report.averageInheritanceDepth(),
                    report.averageOverriddenMethods(), report.averageFields(),
                    report.abc().assignments(), report.abc().branches(), report.abc().conditions(),
                    report.abc().value(), output);
        } catch (IOException | RuntimeException e) {
            System.err.println("Ошибка анализа: " + e.getMessage());
            System.exit(1);
        }
    }

    public static String toJson(JarAnalyzer.Report report) {
        StringBuilder json = new StringBuilder();
        json.append("{\n  \"classCount\": ").append(report.classCount())
                .append(",\n  \"maxInheritanceDepth\": ").append(report.maxInheritanceDepth())
                .append(",\n  \"averageInheritanceDepth\": ").append(report.averageInheritanceDepth())
                .append(",\n  \"averageOverriddenMethods\": ").append(report.averageOverriddenMethods())
                .append(",\n  \"averageFields\": ").append(report.averageFields())
                .append(",\n  \"abc\": ");
        appendAbc(json, report.abc());
        json.append(",\n  \"classes\": [");
        for (int i = 0; i < report.classes().size(); i++) {
            JarAnalyzer.ClassMetrics item = report.classes().get(i);
            json.append(i == 0 ? "\n" : ",\n");
            json.append("    {\"name\": \"").append(escape(item.name()))
                    .append("\", \"inheritanceDepth\": ").append(item.inheritanceDepth())
                    .append(", \"fieldCount\": ").append(item.fieldCount())
                    .append(", \"overriddenMethods\": ").append(item.overriddenMethods())
                    .append(", \"abc\": ");
            appendAbc(json, item.abc());
            json.append('}');
        }
        json.append(report.classes().isEmpty() ? "],\n" : "\n  ],\n");
        json.append("  \"abcDefinition\": \"IINC excluded\"\n}\n");
        return json.toString();
    }

    private static void appendAbc(StringBuilder json, JarAnalyzer.Abc abc) {
        json.append("{\"assignments\": ").append(abc.assignments())
                .append(", \"branches\": ").append(abc.branches())
                .append(", \"conditions\": ").append(abc.conditions())
                .append(", \"value\": ").append(abc.value()).append('}');
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
