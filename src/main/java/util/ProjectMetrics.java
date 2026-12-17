package util;

import java.util.List;

public record ProjectMetrics(
        int classCount,
        int maxInheritanceDepth,
        double avgInheritanceDepth,
        int totalA, int totalB, int totalC,
        double totalAbc,
        double avgOverriddenMethods,
        double avgFields,
        List<ClassMetrics> classes
) {}
