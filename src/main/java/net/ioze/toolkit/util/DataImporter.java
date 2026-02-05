package net.ioze.toolkit.util;

import java.sql.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Handles importing data from List of Maps (e.g. from ExcelHelper) into a database.
 * Supports automatic creation of foreign key records (dictionaries).
 */
public class DataImporter {

    /**
     * Configuration for the data import process, defining mappings and dictionary lookups.
     */
    public static class ImportConfig {
        /**
         * Mapping of CSV/Excel Header -> DB Column Name for the target table.
         */
        public Map<String, String> columnMapping = new HashMap<>();

        /**
         * Key: The DB column name in the TARGET table that acts as the Foreign Key.
         * Value: Definition of how to look up or create the reference.
         */
        public Map<String, DictionaryDef> dictionaries = new HashMap<>();

        /**
         * Default constructor.
         */
        public ImportConfig() {}

        /**
         * Adds a simple column mapping.
         * @param csvHeader The header in the source file.
         * @param dbColumn The target database column.
         * @return This config instance.
         */
        public ImportConfig addMapping(String csvHeader, String dbColumn) {
            columnMapping.put(csvHeader, dbColumn);
            return this;
        }

        /**
         * Adds a dictionary definition for foreign key lookup/creation.
         * @param fkColumn The foreign key column in the target table.
         * @param table The dictionary table name.
         * @param matchColumn The column in dictionary table to match against.
         * @param sourceHeader The header in source file providing the value.
         * @return This config instance.
         */
        public ImportConfig addDictionary(String fkColumn, String table, String matchColumn, String sourceHeader) {
            return addDictionary(fkColumn, table, List.of(matchColumn), List.of(sourceHeader), "id");
        }

        /**
         * Adds a complex dictionary definition.
         * @param fkColumn The foreign key column in the target table.
         * @param table The dictionary table name.
         * @param matchColumns List of columns in dictionary table to match.
         * @param sourceHeaders List of headers in source file.
         * @param idColumn The ID column name in dictionary table (default 'id').
         * @return This config instance.
         */
        public ImportConfig addDictionary(String fkColumn, String table, List<String> matchColumns, List<String> sourceHeaders, String idColumn) {
            dictionaries.put(fkColumn, new DictionaryDef(table, matchColumns, sourceHeaders, idColumn));
            return this;
        }
    }

    /**
     * Definition of a dictionary (lookup table).
     * @param table The table name.
     * @param matchColumns Columns to match.
     * @param sourceHeaders Source headers.
     * @param idColumn ID column name.
     */
    public record DictionaryDef(String table, List<String> matchColumns, List<String> sourceHeaders, String idColumn) {}

    /**
     * Default constructor.
     */
    public DataImporter() {}

    /**
     * Imports data into the database.
     *
     * @param conn        Active JDBC Connection.
     * @param targetTable The name of the table to insert data into.
     * @param data        The data to import (list of rows).
     * @param config      Configuration for mappings and dictionaries.
     * @throws SQLException If a database error occurs.
     */
    public void importData(Connection conn, String targetTable, List<Map<String, Object>> data, ImportConfig config) throws SQLException {
        for (Map<String, Object> row : data) {
            Map<String, Object> recordToInsert = new HashMap<>();

            // 1. Process simple column mappings
            for (Map.Entry<String, String> entry : config.columnMapping.entrySet()) {
                String header = entry.getKey();
                String dbCol = entry.getValue();
                if (row.containsKey(header)) {
                    recordToInsert.put(dbCol, row.get(header));
                }
            }

            // 2. Process dictionaries (Foreign Keys)
            for (Map.Entry<String, DictionaryDef> entry : config.dictionaries.entrySet()) {
                String fkColumn = entry.getKey(); // e.g., "category_id"
                DictionaryDef def = entry.getValue();

                // Extract values for the dictionary lookup from the source row
                List<Object> lookupValues = new ArrayList<>();
                boolean allPresent = true;
                for (String header : def.sourceHeaders) {
                    Object val = row.get(header);
                    if (val == null || val.toString().isBlank()) {
                        allPresent = false;
                        break;
                    }
                    lookupValues.add(val);
                }

                if (!allPresent) {
                    recordToInsert.put(fkColumn, null);
                    continue;
                }

                // Resolve or Create
                long id = resolveReference(conn, def, lookupValues);
                recordToInsert.put(fkColumn, id);
            }

            // 3. Insert into Target Table
            if (!recordToInsert.isEmpty()) {
                insertRow(conn, targetTable, recordToInsert);
            }
        }
    }

    private long resolveReference(Connection conn, DictionaryDef def, List<Object> values) throws SQLException {
        // Try to find existing
        String whereClause = def.matchColumns.stream()
                .map(col -> col + " = ?")
                .collect(Collectors.joining(" AND "));
        
        String selectSql = "SELECT " + def.idColumn + " FROM " + def.table + " WHERE " + whereClause;

        try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
            for (int i = 0; i < values.size(); i++) {
                ps.setObject(i + 1, values.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }

        // Not found, create new
        String cols = String.join(", ", def.matchColumns);
        String placeholders = def.matchColumns.stream().map(c -> "?").collect(Collectors.joining(", "));
        String insertSql = "INSERT INTO " + def.table + " (" + cols + ") VALUES (" + placeholders + ")";

        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.size(); i++) {
                ps.setObject(i + 1, values.get(i));
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                } else {
                    throw new SQLException("Failed to retrieve ID for new dictionary entry in " + def.table);
                }
            }
        }
    }

    private void insertRow(Connection conn, String table, Map<String, Object> row) throws SQLException {
        String cols = String.join(", ", row.keySet());
        String placeholders = row.keySet().stream().map(k -> "?").collect(Collectors.joining(", "));
        String sql = "INSERT INTO " + table + " (" + cols + ") VALUES (" + placeholders + ")";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            for (Object val : row.values()) {
                ps.setObject(i++, val);
            }
            ps.executeUpdate();
        }
    }
}