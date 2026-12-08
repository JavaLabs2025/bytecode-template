package org.example;

import org.example.analyzer.ClassInfo;
import org.example.analyzer.DepthCalculator;
import org.example.analyzer.JarClassScanner;
import org.example.analyzer.OverriddenMethodsCalculator;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class JarAnalyzerCli {
    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length != 1 || args[0].isBlank()) {
            err.println("Usage: <jar-file>");
            return 2;
        }

        Path jarPath;
        try {
            jarPath = Path.of(args[0]);
        } catch (InvalidPathException e) {
            err.println("Invalid JAR path: " + e.getMessage());
            return 2;
        }

        try {
            List<ClassInfo> classes = new JarClassScanner().scan(jarPath);
            Map<String, Integer> depths = new DepthCalculator().calculate(classes);
            Map<String, Integer> overrides = new OverriddenMethodsCalculator().calculate(classes);
            for (ClassInfo info : classes) {
                printClass(info, depths.get(info.name()), overrides.get(info.name()), out);
            }
            return 0;
        } catch (IOException e) {
            err.println("Cannot read JAR " + jarPath + ": " + e.getMessage());
            return 1;
        }
    }

    private static void printClass(ClassInfo info, Integer depth, Integer overrides, PrintStream out) {
        boolean isInterface = (info.access() & Opcodes.ACC_INTERFACE) != 0;
        out.print(isInterface ? "interface " : "class ");
        out.print(toDisplayName(info.name()));
        if (!isInterface && info.superName() != null) {
            out.print(" extends " + toDisplayName(info.superName()));
        }
        List<String> interfaces = info.interfaces();
        if (!interfaces.isEmpty()) {
            out.print(isInterface ? " extends " : " implements ");
            out.print(String.join(", ", interfaces.stream().map(JarAnalyzerCli::toDisplayName).toList()));
        }
        if (depth != null) {
            out.print(" | depth=" + depth);
        }
        if (overrides != null) {
            out.print(" | overrides=" + overrides);
        }
        out.println();
    }

    private static String toDisplayName(String internalName) {
        return internalName.replace('/', '.');
    }
}
