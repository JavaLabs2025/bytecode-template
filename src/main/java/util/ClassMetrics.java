package util;

public record ClassMetrics(
        String name,
        boolean isInterface,
        String superName,
        int depth,
        int a, int b, int c,
        double abc,
        int overriddenMethods,
        int fieldCount
) {}