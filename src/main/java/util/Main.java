package util;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

public class Main {
    private static final String DEFAULT_OUT = null;
    private static final String NO_FILE = null;

    public static void main(String[] args) throws IOException {
        String jarPath = null;
        String outPath = DEFAULT_OUT;
        boolean api = true;
        boolean outSpecified = false;

        System.out.println("Entry path to .jar. optional '--out' for report's file name. '--api' to choose method.");

        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "-out", "--out" -> {
                    outSpecified = true;
                    if (i + 1 < args.length && !args[i + 1].startsWith("-")) {
                        outPath = args[++i];
                    } else {
                        outPath = NO_FILE;
                    }
                }
                case "--api" -> {
                    if (i + 1 >= args.length) {
                        fail("--api requires value: asm | classfile");

                    }
                    String apiSet = args[++i].toLowerCase(Locale.ROOT);
                    if (!apiSet.equals("asm") && !apiSet.equals("classfile")) {
                        fail("unknown value " + api + ". available: asm | classfile");
                    }
                    api = apiSet.equals("asm");
                }
                default -> {
                    if (a.startsWith("-")) {
                        fail("unknown command: " + a);
                    }
                    if (jarPath != null) {
                        fail("path to jar is already set: " + jarPath);
                    }
                    jarPath = a;
                }
            }
        }
        if (jarPath == null) {
            fail("path to .jar is required");
        }
        analyze(jarPath, outPath, api);
    }

    private static void analyze(String jarPath, String outPath, Boolean api) {
        try {
            Map<String, ClassData> classesMetrics = JarParser.ParseJar(jarPath, api);
            System.out.println("found " + classesMetrics.size() + " classes");
            printAnalyze(classesMetrics, outPath);
        } catch (IOException e) {
            System.out.println("IO exception. unable to read .jar: " + e.getMessage());
        }
    }

    private static void printAnalyze(Map<String, ClassData> statistics, String outPath) throws IOException {
        ProjectMetrics m = MetricsAggregator.aggregate(statistics);
        if (outPath != null){
            JsonReporter.write(m, outPath);
        } else {
            for (ClassMetrics cm : m.classes()) {
                System.out.printf("%-50s %s depth=%d ABC=%d/%d/%d (%.2f) overridden=%d fields=%d%n",
                        cm.name(),
                        cm.isInterface() ? "[interface]" : "[class]    ",
                        cm.depth(),
                        cm.a(), cm.b(), cm.c(), cm.abc(),
                        cm.overriddenMethods(),
                        cm.fieldCount());
            }
        }
    }

    private static void fail(String msg) {
        System.err.println("Exception: " + msg);
        //System.exit(1);
    }
}
