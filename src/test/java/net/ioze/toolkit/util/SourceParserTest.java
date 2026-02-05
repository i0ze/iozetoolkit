package net.ioze.toolkit.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SourceParserTest {

    @TempDir
    Path tempDir;

    @Test
    void testParseJson() throws IOException {
        Path jsonFile = tempDir.resolve("test.json");
        String jsonContent = "[ {\"name\": \"Alice\", \"age\": \"30\"}, {\"name\": \"Bob\", \"age\": \"25\"} ]";
        Files.writeString(jsonFile, jsonContent);

        List<Map<String, Object>> result = SourceParser.parseJson(jsonFile.toFile());
        
        assertEquals(2, result.size());
        assertEquals("Alice", result.get(0).get("name"));
        assertEquals("30", result.get(0).get("age"));
    }

    @Test
    void testParseCsv() throws IOException {
        Path csvFile = tempDir.resolve("test.csv");
        String csvContent = "name,age\nAlice,30\nBob,25";
        Files.writeString(csvFile, csvContent);

        List<Map<String, Object>> result = SourceParser.parseCsv(csvFile.toFile());
        
        assertEquals(2, result.size());
        assertEquals("Alice", result.get(0).get("name"));
        assertEquals("30", result.get(0).get("age"));
    }
}
