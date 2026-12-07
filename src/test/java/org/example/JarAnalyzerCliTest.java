package org.example;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JarAnalyzerCliTest {
    @Test
    void printsClassesFromJarArgument() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[]{"src/main/resources/sample.jar"},
                new PrintStream(output), new PrintStream(errors));

        assertEquals(0, status);
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("P3 extends X"));
        assertEquals("", errors.toString(StandardCharsets.UTF_8));
    }

    @Test
    void explainsMissingArgument() {
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[0], new PrintStream(new ByteArrayOutputStream()),
                new PrintStream(errors));

        assertEquals(2, status);
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Usage:"));
    }

    @Test
    void reportsUnreadableJar() {
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[]{"missing.jar"},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(errors));

        assertEquals(1, status);
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("missing.jar"));
    }
}
