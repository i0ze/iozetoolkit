package net.ioze.toolkit.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DataImporterTest {

    private Connection conn;

    @BeforeEach
    void setUp() throws Exception {
        conn = DriverManager.getConnection("jdbc:h2:mem:test;DB_CLOSE_DELAY=-1");
        try (Statement stmt = conn.createStatement()) {
            // Target table: Products
            stmt.execute("CREATE TABLE products (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255), category_id INT, manufacturer_id INT)");
            
            // Dictionary 1: Categories (Simple)
            stmt.execute("CREATE TABLE categories (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255))");
            
            // Dictionary 2: Manufacturers (Composite: Name + Country)
            stmt.execute("CREATE TABLE manufacturers (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255), country VARCHAR(255))");
        }
    }

    @AfterEach
    void tearDown() throws Exception {
        if (conn != null) conn.close();
    }

    @Test
    void importData_shouldImportAndCreateDictionaries() throws Exception {
        // Given
        List<Map<String, Object>> data = List.of(
            Map.of("ProductName", "Laptop", "CatName", "Electronics", "MfgName", "Dell", "MfgCountry", "USA"),
            Map.of("ProductName", "Mouse", "CatName", "Electronics", "MfgName", "Logitech", "MfgCountry", "Swiss"),
            Map.of("ProductName", "Desk", "CatName", "Furniture", "MfgName", "IKEA", "MfgCountry", "Sweden"),
            Map.of("ProductName", "Monitor", "CatName", "Electronics", "MfgName", "Dell", "MfgCountry", "USA") // Re-use Dell/USA and Electronics
        );

        DataImporter importer = new DataImporter();
        DataImporter.ImportConfig config = new DataImporter.ImportConfig()
                .addMapping("ProductName", "name")
                .addDictionary("category_id", "categories", "name", "CatName")
                .addDictionary("manufacturer_id", "manufacturers", List.of("name", "country"), List.of("MfgName", "MfgCountry"), "id");

        // When
        importer.importData(conn, "products", data, config);

        // Then
        try (Statement stmt = conn.createStatement()) {
            // Check Products
            ResultSet rs = stmt.executeQuery("SELECT count(*) FROM products");
            rs.next();
            assertThat(rs.getInt(1)).isEqualTo(4);

            // Check Categories (Electronics, Furniture) -> 2
            rs = stmt.executeQuery("SELECT count(*) FROM categories");
            rs.next();
            assertThat(rs.getInt(1)).isEqualTo(2);

            // Check Manufacturers (Dell/USA, Logitech/Swiss, IKEA/Sweden) -> 3
            rs = stmt.executeQuery("SELECT count(*) FROM manufacturers");
            rs.next();
            assertThat(rs.getInt(1)).isEqualTo(3);
            
            // Verify FKs
            rs = stmt.executeQuery("SELECT p.name, c.name, m.name FROM products p " +
                    "JOIN categories c ON p.category_id = c.id " +
                    "JOIN manufacturers m ON p.manufacturer_id = m.id " +
                    "WHERE p.name = 'Monitor'");
            rs.next();
            assertThat(rs.getString(2)).isEqualTo("Electronics");
            assertThat(rs.getString(3)).isEqualTo("Dell");
        }
    }
}
