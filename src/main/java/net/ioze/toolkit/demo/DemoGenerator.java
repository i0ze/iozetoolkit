package net.ioze.toolkit.demo;

import net.ioze.toolkit.scaffold.Scaffolder;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.nio.file.Path;
import java.util.EnumSet;

public class DemoGenerator {
    public static void main(String[] args) throws Exception {
        // 1. Setup DB
        String url = "jdbc:h2:file:./demo_db";
        try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("DROP TABLE IF EXISTS vending_machine");
                stmt.execute("""
                    CREATE TABLE vending_machine (
                        id IDENTITY PRIMARY KEY,
                        serial_number VARCHAR(255),
                        model VARCHAR(100),
                        is_active BOOLEAN,
                        last_service TIMESTAMP,
                        total_income DOUBLE
                    )
                """);
            }
        }

        // 2. Run Scaffolder
        Scaffolder scaffolder = new Scaffolder();
        System.out.println("Generating code...");
        
        Scaffolder.ScaffoldingOptions options = new Scaffolder.ScaffoldingOptions()
            .setEnableJwtAuth(true);

        // Generate Backend only (No JavaFX View)
        scaffolder.generate(
            url, "sa", "",
            "src/main/java", // Output dir
            "net.ioze.toolkit.demo", // Base package
            EnumSet.of(
                Scaffolder.Component.MODEL, 
                Scaffolder.Component.REPO, 
                Scaffolder.Component.CONTROLLER, 
                Scaffolder.Component.CLIENT, 
                Scaffolder.Component.CLIENT_REPO
            ),
            options
        );
        
        System.out.println("Done! Check net.ioze.toolkit.demo package.");
    }
}
