package org.example;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MetricsCliTest {
    @Test
    void writesReportToRequestedPath(@TempDir Path directory) throws IOException {
        Path archive = createArchive(directory);
        Path report = directory.resolve("custom report.json");

        assertEquals(0, MetricsCli.run(new String[]{archive.toString(), report.toString()}));

        var json = JsonParser.parseString(Files.readString(report)).getAsJsonObject();
        assertEquals(archive.toString(), json.get("archive").getAsString());
    }

    @Test
    void protectsInputArchiveFromBeingOverwritten(@TempDir Path directory) throws IOException {
        Path archive = createArchive(directory);
        byte[] original = Files.readAllBytes(archive);

        assertEquals(1, MetricsCli.run(new String[]{archive.toString(), archive.toString()}));
        assertArrayEquals(original, Files.readAllBytes(archive));
    }

    private static Path createArchive(Path directory) throws IOException {
        Path archive = directory.resolve("sample archive.jar");
        try (var jar = new JarOutputStream(Files.newOutputStream(archive))) {
            jar.finish();
        }
        return archive;
    }
}
