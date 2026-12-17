package util;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class JarParser {
    public static Map<String, ClassData> ParseJar(String path, Boolean api) throws IOException {
        Map<String, ClassData> all = new HashMap<>();
        //JarFile sampleJar = new JarFile(path);
        ClassCollector collectorASM = new ClassCollectorASM();
        ClassCollector collectorClassFile = new ClassCollectorClassFile();
        try (JarFile sampleJar = new JarFile(path)) {
            Enumeration<JarEntry> enumeration = sampleJar.entries();

            while (enumeration.hasMoreElements()) {
                JarEntry jarEntry = enumeration.nextElement();
                String entryName = jarEntry.getName();
                if (!entryName.endsWith(".class")) continue;
                if (entryName.startsWith("META-INF/")) continue;
                if (entryName.endsWith("module-info.class")) continue;
                if (entryName.endsWith("package-info.class")) continue;

                String className = entryName
                        .substring(0, entryName.length() - ".class".length())
                        .replace('/', '.');

                if (api) {
                    try (InputStream in = sampleJar.getInputStream(jarEntry)) {
                        ClassData data = collectorASM.collect(in);
                        all.put(className, data);
                    }
                } else {
                    try(InputStream in = sampleJar.getInputStream(jarEntry)){
                        ClassData data = collectorClassFile.collect(in);
                        all.put(className, data);
                    }
                    //throw new UnsupportedOperationException("Class-File API analyzer not implemented yet");
                }
            }
        }
        return all;
    }
}
