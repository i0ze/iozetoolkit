package net.ioze.toolkit.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility to parse data sources (JSON, CSV, Excel) into a generic format
 * suitable for the DataImporter.
 */
public class SourceParser {

    /**
     * Private constructor to prevent instantiation.
     */
    private SourceParser() {}

    private static final ObjectMapper jsonMapper = new ObjectMapper();
    private static final CsvMapper csvMapper = new CsvMapper();

    /**
     * Parses multiple files and aggregates the results.
     * @param files The list of files to parse.
     * @return A consolidated list of data rows.
     */
    public static List<Map<String, Object>> parse(List<File> files) {
        List<Map<String, Object>> combined = new ArrayList<>();
        if (files == null) return combined;

        for (File f : files) {
            try {
                combined.addAll(parse(f));
            } catch (Exception e) {
                System.err.println("Failed to parse " + f.getName() + ": " + e.getMessage());
            }
        }
        return combined;
    }

    /**
     * Parses a single file based on its extension.
     * @param file The file to parse.
     * @return A list of data rows.
     * @throws IOException If parsing fails.
     */
    public static List<Map<String, Object>> parse(File file) throws IOException {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".json")) {
            return parseJson(file);
        } else if (name.endsWith(".csv")) {
            return parseCsv(file);
        } else if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
            return parseExcel(file);
        }
        throw new IllegalArgumentException("Unsupported file format: " + name);
    }

    /**
     * Parses a JSON file containing an array of objects.
     * @param file The JSON file.
     * @return A list of data rows.
     * @throws IOException If parsing fails.
     */
    public static List<Map<String, Object>> parseJson(File file) throws IOException {
        List<Map<String, Object>> result = new ArrayList<>();
        JsonNode root = jsonMapper.readTree(file);

        if (root.isArray()) {
            for (JsonNode node : root) {
                result.add(flatten(node));
            }
        } else if (root.isObject()) {
            result.add(flatten(root));
        }

        return result;
    }

    /**
     * Parses a CSV file with a header row.
     * Automatically detects separator (comma or semicolon).
     * @param file The CSV file.
     * @return A list of data rows.
     * @throws IOException If parsing fails.
     */
    public static List<Map<String, Object>> parseCsv(File file) throws IOException {
        // Auto-detect separator
        char separator = ',';
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String firstLine = reader.readLine();
            if (firstLine != null) {
                long commas = firstLine.chars().filter(ch -> ch == ',').count();
                long semicolons = firstLine.chars().filter(ch -> ch == ';').count();
                if (semicolons > commas) {
                    separator = ';';
                }
            }
        }

        CsvSchema schema = CsvSchema.emptySchema().withHeader().withColumnSeparator(separator);
        MappingIterator<Map<String, Object>> it = csvMapper
                .readerFor(new TypeReference<Map<String, Object>>() {})
                .with(schema)
                .readValues(file);
        return it.readAll();
    }

    /**
     * Parses an Excel file (.xlsx).
     * @param file The Excel file.
     * @return A list of data rows.
     * @throws IOException If parsing fails.
     */
    public static List<Map<String, Object>> parseExcel(File file) throws IOException {
        List<Map<String, Object>> result = new ArrayList<>();
        try (FileInputStream fis = new FileInputStream(file);
             Workbook workbook = new XSSFWorkbook(fis)) {
            
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) return result;

            List<String> headers = new ArrayList<>();
            for (Cell cell : headerRow) {
                headers.add(getCellValueAsString(cell));
            }

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                Map<String, Object> map = new HashMap<>();
                for (int j = 0; j < headers.size(); j++) {
                    Cell cell = row.getCell(j, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
                    map.put(headers.get(j), getCellValue(cell));
                }
                result.add(map);
            }
        }
        return result;
    }

    private static String getCellValueAsString(Cell cell) {
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> String.valueOf(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    private static Object getCellValue(Cell cell) {
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> cell.getNumericCellValue();
            case BOOLEAN -> cell.getBooleanCellValue();
            default -> null;
        };
    }

    private static Map<String, Object> flatten(JsonNode node) {
        Map<String, Object> map = new HashMap<>();
        node.fields().forEachRemaining(entry -> {
            JsonNode val = entry.getValue();
            if (val.isTextual()) {
                map.put(entry.getKey(), val.asText());
            } else if (val.isInt()) {
                map.put(entry.getKey(), val.asInt());
            } else if (val.isDouble()) {
                map.put(entry.getKey(), val.asDouble());
            } else if (val.isBoolean()) {
                map.put(entry.getKey(), val.asBoolean());
            } else if (val.isValueNode()) {
                map.put(entry.getKey(), val.asText());
            }
        });
        return map;
    }
}