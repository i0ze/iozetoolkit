package net.ioze.toolkit.scaffold;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ScaffolderTest {

    @TempDir
    Path tempDir;

    @Test
    void testScaffoldingGeneration() throws Exception {
        // Setup H2 DB
        String url = "jdbc:h2:mem:scaffold_test;DB_CLOSE_DELAY=-1";
        try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE users (id IDENTITY PRIMARY KEY, username VARCHAR(255), active BOOLEAN)");
            }
        }

        Scaffolder scaffolder = new Scaffolder();
        scaffolder.generate(url, "sa", "", tempDir.toString(), "com.example");

        // Verify Client Repo (Generic)
        File clientRepo = tempDir.resolve("com/example/repo/UserRepository.java").toFile();
        assertTrue(clientRepo.exists(), "Client Repository should be generated");
        
        String repoContent = Files.readString(clientRepo.toPath());
        assertTrue(repoContent.contains("public class User"), "Repository should have correct class name");
        assertTrue(!repoContent.contains("@Inject"), "Repository should NOT have Android/Hilt annotations");

        // Verify JavaFX View
        File fxController = tempDir.resolve("com/example/view/UserController.java").toFile();
        assertTrue(fxController.exists(), "JavaFX Controller should be generated");
        
        String controllerContent = Files.readString(fxController.toPath());
        assertTrue(!controllerContent.contains("FXMLLoader"), "Controller should NOT use FXMLLoader");
        assertTrue(controllerContent.contains("@FXML"), "Controller should use @FXML");
        assertTrue(controllerContent.contains("AdvancedTable"), "Controller should use AdvancedTable");

        // Verify FXML
        File fxml = tempDir.resolve("src/main/resources/com/example/view/UserView.fxml").toFile();
        // Fallback check if resource logic differs in test environment
        if (!fxml.exists()) {
             fxml = tempDir.resolve("com/example/view/UserView.fxml").toFile();
        }
        assertTrue(fxml.exists(), "FXML file should be generated at " + fxml.getAbsolutePath());
        
        String fxmlContent = Files.readString(fxml.toPath());
        assertTrue(fxmlContent.contains("fx:controller=\"com.example.view.UserController\""), "FXML should link to Controller");
    }

    @Test
    void testScaffoldingWithOptions() throws Exception {
        // Setup H2 DB
        String url = "jdbc:h2:mem:scaffold_opts_test;DB_CLOSE_DELAY=-1";
        try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE users (id IDENTITY PRIMARY KEY, username VARCHAR(255))");
            }
        }

        Scaffolder scaffolder = new Scaffolder();
        Scaffolder.ScaffoldingOptions options = new Scaffolder.ScaffoldingOptions()
                .setApiPrefix("/api/v2")
                .setEnableJwtAuth(true);

        // Generate into a sub-folder to avoid conflict with other test
        Path outputDir = tempDir.resolve("opts");
        scaffolder.generate(url, "sa", "", outputDir.toString(), "com.example.opts", EnumSet.allOf(Scaffolder.Component.class), options);

        // 1. Verify AuthMiddleware
        File middleware = outputDir.resolve("com/example/opts/controller/AuthMiddleware.java").toFile();
        assertTrue(middleware.exists(), "AuthMiddleware should be generated");

        // 2. Verify Controller Prefix and Auth
        File controller = outputDir.resolve("com/example/opts/controller/UserController.java").toFile();
        assertTrue(controller.exists(), "Controller should be generated");
        String controllerContent = Files.readString(controller.toPath());
        System.out.println("Generated Controller Content:\n" + controllerContent);
        
        assertTrue(controllerContent.contains("/api/v2/user"), "Controller should use custom prefix");
        assertTrue(controllerContent.contains("AuthMiddleware"), "Controller should refer to AuthMiddleware");
        assertTrue(controllerContent.contains("app.before"), "Controller should register middleware");

        // 3. Verify Client Prefix
        File client = outputDir.resolve("com/example/opts/client/UserClient.java").toFile();
        assertTrue(client.exists(), "Client should be generated");
        String clientContent = Files.readString(client.toPath());
        assertTrue(clientContent.contains("/api/v2/user"), "Client should use custom prefix");
    }
}
