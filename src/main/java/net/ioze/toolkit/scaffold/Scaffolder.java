package net.ioze.toolkit.scaffold;

import lombok.Getter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Code generator for rapid backend development.
 * <p>
 * Connects to a database via JDBC and generates a complete backend stack for each table:
 * <ul>
 *     <li><b>Model</b>: POJO with Lombok annotations.</li>
 *     <li><b>Repository</b>: Jdbi3 SQL Object interface.</li>
 *     <li><b>Controller</b>: Javalin controller with CRUD endpoints.</li>
 *     <li><b>Client</b>: Retrofit2 interface for client-side consumption.</li>
 *     <li><b>Android Repo</b>: Hilt-ready repository for Android.</li>
 *     <li><b>JavaFX View</b>: Table + Form view.</li>
 * </ul>
 */
public class Scaffolder {

    /**
     * Configuration for the scaffolding process.
     */
    public static class ScaffoldingOptions {
        private String apiPrefix = "/api";
        private boolean enableJwtAuth = false;

        public ScaffoldingOptions setApiPrefix(String apiPrefix) {
            // Ensure prefix starts with / and does not end with /
            if (!apiPrefix.startsWith("/")) apiPrefix = "/" + apiPrefix;
            if (apiPrefix.endsWith("/")) apiPrefix = apiPrefix.substring(0, apiPrefix.length() - 1);
            this.apiPrefix = apiPrefix;
            return this;
        }

        public ScaffoldingOptions setEnableJwtAuth(boolean enableJwtAuth) {
            this.enableJwtAuth = enableJwtAuth;
            return this;
        }

        public String getApiPrefix() {
            return apiPrefix;
        }

        public boolean isEnableJwtAuth() {
            return enableJwtAuth;
        }
    }

    /**
     * Components that can be generated.
     */
    public enum Component {
        MODEL, REPO, CONTROLLER, CLIENT, CLIENT_REPO, JAVAFX_VIEW
    }

    /**
     * Generates scaffolding code with default options.
     */
    public void generate(String dbUrl, String user, String pass, String outputDir, String basePackage) {
        generate(dbUrl, user, pass, outputDir, basePackage, java.util.EnumSet.allOf(Component.class), new ScaffoldingOptions());
    }

    /**
     * Generates scaffolding code with specific components and default options.
     */
    public void generate(String dbUrl, String user, String pass, String outputDir, String basePackage, java.util.Set<Component> components) {
        generate(dbUrl, user, pass, outputDir, basePackage, components, new ScaffoldingOptions());
    }

    /**
     * Generates scaffolding code with custom options.
     */
    public void generate(String dbUrl, String user, String pass, String outputDir, String basePackage, java.util.Set<Component> components, ScaffoldingOptions options) {
        try (Connection conn = DriverManager.getConnection(dbUrl, user, pass)) {
            DatabaseMetaData meta = conn.getMetaData();
            ResultSet tables = meta.getTables(null, null, null, new String[]{"TABLE"});

            List<String> generatedEntities = new ArrayList<>();

            // Generate Auth Middleware if needed (once)
            if (options.isEnableJwtAuth() && components.contains(Component.CONTROLLER)) {
                generateAuthMiddleware(outputDir, basePackage);
            }

            // Generate OpenAPI Config (once)
            if (components.contains(Component.CONTROLLER)) {
                generateOpenApiConfig(outputDir, basePackage);
            }

            while (tables.next()) {
                String tableName = tables.getString("TABLE_NAME");
                if (tableName.equalsIgnoreCase("flyway_schema_history") || tableName.equalsIgnoreCase("sqlite_sequence")) {
                    continue;
                }
                String entityName = generateForTable(conn, tableName, outputDir, basePackage, components, options);
                generatedEntities.add(entityName);
            }

            if (components.contains(Component.CLIENT)) {
                generateClientFactory(generatedEntities, outputDir, basePackage);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String generateForTable(Connection conn, String tableName, String outputDir, String basePackage, java.util.Set<Component> components, ScaffoldingOptions options) throws SQLException, IOException {
        String entityName = singularize(toPascalCase(tableName));
        List<ColumnInfo> columns = getColumns(conn, tableName);

        if (components.contains(Component.MODEL)) {
            generateModel(entityName, columns, outputDir, basePackage);
        }
        if (components.contains(Component.REPO)) {
            generateRepository(tableName, entityName, columns, outputDir, basePackage);
        }
        if (components.contains(Component.CONTROLLER)) {
            generateController(tableName, entityName, outputDir, basePackage, options);
        }
        if (components.contains(Component.CLIENT)) {
            generateClient(tableName, entityName, outputDir, basePackage, options);
        }
        if (components.contains(Component.CLIENT_REPO)) {
            generateClientRepository(entityName, outputDir, basePackage);
        }
        if (components.contains(Component.JAVAFX_VIEW)) {
            generateJavaFxView(entityName, columns, outputDir, basePackage);
        }
        return entityName;
    }

    private List<ColumnInfo> getColumns(Connection conn, String tableName) throws SQLException {
        List<ColumnInfo> columns = new ArrayList<>();
        DatabaseMetaData meta = conn.getMetaData();
        ResultSet rs = meta.getColumns(null, null, tableName, null);
        while (rs.next()) {
            String name = rs.getString("COLUMN_NAME");
            int type = rs.getInt("DATA_TYPE");
            columns.add(new ColumnInfo(name, mapType(type)));
        }
        return columns;
    }

    private String mapType(int jdbcType) {
        return switch (jdbcType) {
            case Types.VARCHAR, Types.CHAR, Types.LONGVARCHAR, Types.CLOB -> "String";
            case Types.INTEGER, Types.SMALLINT, Types.TINYINT, Types.BIGINT -> "Long";
            case Types.FLOAT, Types.DOUBLE, Types.DECIMAL, Types.NUMERIC -> "Double";
            case Types.BOOLEAN, Types.BIT -> "Boolean";
            case Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE -> "LocalDateTime";
            case Types.DATE -> "LocalDate";
            default -> "String";
        };
    }

    private void generateModel(String entityName, List<ColumnInfo> columns, String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".model";

        StringBuilder imports = new StringBuilder();
        imports.append("package ").append(packagePath).append(";\n\n");
        imports.append("import lombok.*;\n");

        boolean hasTime = columns.stream().anyMatch(c -> c.type.equals("LocalDateTime"));
        boolean hasDate = columns.stream().anyMatch(c -> c.type.equals("LocalDate"));

        if (hasTime) imports.append("import java.time.LocalDateTime;\n");
        if (hasDate) imports.append("import java.time.LocalDate;\n");

        boolean hasId = columns.stream().anyMatch(c -> c.name.equalsIgnoreCase("id"));
        if (!hasId) {
            columns = new ArrayList<>(columns);
            columns.add(0, new ColumnInfo("id", "Long"));
        }

        String content = """
                %s
                @Data
                @NoArgsConstructor
                @AllArgsConstructor
                @Builder
                public class %s {
                    %s
                }
                """.formatted(
                        imports.toString(),
                        entityName,
                        columns.stream().map(c -> "private " + c.type + " " + toCamelCase(c.name) + ";").collect(Collectors.joining("\n    "))
                );
        write(outputDir, packagePath, entityName + ".java", content);
    }

    private void generateRepository(String tableName, String entityName, List<ColumnInfo> columns, String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".repo";
        String modelPackage = basePackage + ".model." + entityName;

        String colNames = columns.stream()
                .filter(c -> !c.name.equalsIgnoreCase("id"))
                .map(c -> c.name)
                .collect(Collectors.joining(", "));

        String colValues = columns.stream()
                .filter(c -> !c.name.equalsIgnoreCase("id"))
                .map(c -> ":" + toCamelCase(c.name))
                .collect(Collectors.joining(", "));

        String updateSet = columns.stream()
                .filter(c -> !c.name.equalsIgnoreCase("id")) // Skip ID in update set
                .map(c -> c.name + " = :" + toCamelCase(c.name))
                .collect(Collectors.joining(", "));

        String content = """
                package %s;
                
                import %s;
                import org.jdbi.v3.sqlobject.config.RegisterBeanMapper;
                import org.jdbi.v3.sqlobject.customizer.Bind;
                import org.jdbi.v3.sqlobject.customizer.BindBean;
                import org.jdbi.v3.sqlobject.statement.GetGeneratedKeys;
                import org.jdbi.v3.sqlobject.statement.SqlQuery;
                import org.jdbi.v3.sqlobject.statement.SqlUpdate;
                import java.util.List;
                import java.util.Optional;
                
                @RegisterBeanMapper(%s.class)
                public interface %sRepo {
                    @SqlQuery("SELECT * FROM %s")
                    List<%s> findAll();
                    
                    @SqlQuery("SELECT * FROM %s WHERE id = :id")
                    Optional<%s> findById(@Bind("id") long id);
                    
                    @SqlUpdate("INSERT INTO %s (%s) VALUES (%s)")
                    @GetGeneratedKeys
                    long insert(@BindBean %s entity);
                    
                    @SqlUpdate("UPDATE %s SET %s WHERE id = :id")
                    void update(@BindBean %s entity);
                    
                    @SqlUpdate("DELETE FROM %s WHERE id = :id")
                    void delete(@Bind("id") long id);
                }                """.formatted(
                        packagePath, modelPackage, entityName, entityName,
                        tableName, entityName,
                        tableName, entityName,
                        tableName, colNames, colValues, entityName,
                        tableName, updateSet, entityName,
                        tableName
                );
        write(outputDir, packagePath, entityName + "Repo.java", content);
    }

    private void generateAuthMiddleware(String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".controller";

        String content = """
                package %s;
                
                import io.javalin.http.Context;
                import io.javalin.http.UnauthorizedResponse;
                import net.ioze.toolkit.util.JwtUtils;
                
                public class AuthMiddleware {
                    private static JwtUtils jwtUtils;
                
                    public static void configure(JwtUtils jwt) {
                        jwtUtils = jwt;
                    }
                
                    public static void authenticate(Context ctx) {
                        if (jwtUtils == null) {
                            throw new IllegalStateException("AuthMiddleware not configured. Call configure(jwtUtils) first.");
                        }
                
                        String header = ctx.header("Authorization");
                        if (header == null || !header.startsWith("Bearer ")) {
                            throw new UnauthorizedResponse("Missing or invalid Authorization header");
                        }
                
                        String token = header.substring(7);
                        try {
                            jwtUtils.validateToken(token);
                            // Optionally set user in context: ctx.attribute("user", jwtUtils.extractSubject(token));
                        } catch (Exception e) {
                            throw new UnauthorizedResponse("Invalid token");
                        }
                    }
                }
                """.formatted(packagePath);
        write(outputDir, packagePath, "AuthMiddleware.java", content);
    }

    private void generateOpenApiConfig(String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".controller";

        String content = """
                package %s;
                
                import io.javalin.config.JavalinConfig;
                import io.javalin.openapi.plugin.OpenApiPlugin;
                import io.javalin.openapi.plugin.swagger.SwaggerPlugin;
                
                public class OpenApiConfig {
                    public static void configure(JavalinConfig config) {
                        config.registerPlugin(new OpenApiPlugin(pluginConfig -> {
                            pluginConfig.withDocumentationPath("/openapi");
                            pluginConfig.withDefinitionConfiguration((version, definition) -> definition
                                .withOpenApiInfo(info -> info.setTitle("Generated API"))
                            );
                        }));
                        config.registerPlugin(new SwaggerPlugin(swaggerConfig -> {}));
                    }
                }
                """.formatted(packagePath);
        write(outputDir, packagePath, "OpenApiConfig.java", content);
    }

    private void generateController(String tableName, String entityName, String outputDir, String basePackage, ScaffoldingOptions options) throws IOException {
        String packagePath = basePackage + ".controller";
        String repoPackage = basePackage + ".repo." + entityName + "Repo";
        String modelPackage = basePackage + ".model." + entityName;
        String lowerEntity = entityName.toLowerCase();

        String apiPath = options.getApiPrefix() + "/" + lowerEntity;

        String authLogic = "";
        if (options.isEnableJwtAuth()) {
            authLogic = "app.before(\"" + apiPath + "/*\", AuthMiddleware::authenticate);\n        " +
                        "app.before(\"" + apiPath + "\", AuthMiddleware::authenticate);\n        ";
        }

        String content = """
                package %s;
                
                import io.javalin.Javalin;
                import io.javalin.http.Context;
                import io.javalin.openapi.*;
                import org.jdbi.v3.core.Jdbi;
                import %s;
                import %s;
                
                public class %sController {
                    private static %sRepo repo;
                    
                    public static void register(Javalin app, Jdbi jdbi) {
                        repo = jdbi.onDemand(%sRepo.class);
                        %sapp.get("%s", %sController::getAll);
                        app.get("%s/{id}", %sController::getOne);
                        app.post("%s", %sController::create);
                        app.put("%s/{id}", %sController::update);
                        app.delete("%s/{id}", %sController::delete);
                    }
                    
                    @OpenApi(
                        summary = "Get all %ss",
                        operationId = "getAll%s",
                        path = "%s",
                        methods = HttpMethod.GET,
                        tags = {"%s"},
                        responses = {
                            @OpenApiResponse(status = "200", content = @OpenApiContent(from = %s[].class))
                        }
                    )
                    public static void getAll(Context ctx) {
                        ctx.json(repo.findAll());
                    }
                    
                    @OpenApi(
                        summary = "Get %s by ID",
                        operationId = "getOne%s",
                        path = "%s/{id}",
                        methods = HttpMethod.GET,
                        tags = {"%s"},
                        pathParams = {
                            @OpenApiParam(name = "id", type = Long.class, description = "The ID of the %s")
                        },
                        responses = {
                            @OpenApiResponse(status = "200", content = @OpenApiContent(from = %s.class)),
                            @OpenApiResponse(status = "404")
                        }
                    )
                    public static void getOne(Context ctx) {
                        long id = Long.parseLong(ctx.pathParam("id"));
                        var entity = repo.findById(id);
                        if (entity.isPresent()) {
                            ctx.json(entity.get());
                        } else {
                            ctx.status(404);
                        }
                    }
                    
                    @OpenApi(
                        summary = "Create %s",
                        operationId = "create%s",
                        path = "%s",
                        methods = HttpMethod.POST,
                        tags = {"%s"},
                        requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = %s.class)),
                        responses = {
                            @OpenApiResponse(status = "201", content = @OpenApiContent(from = %s.class))
                        }
                    )
                    public static void create(Context ctx) {
                        %s entity = ctx.bodyAsClass(%s.class);
                        long id = repo.insert(entity);
                        ctx.status(201).json(repo.findById(id).orElseThrow());
                    }
                    
                    @OpenApi(
                        summary = "Update %s",
                        operationId = "update%s",
                        path = "%s/{id}",
                        methods = HttpMethod.PUT,
                        tags = {"%s"},
                        pathParams = {
                            @OpenApiParam(name = "id", type = Long.class, description = "The ID of the %s")
                        },
                        requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = %s.class)),
                        responses = {
                            @OpenApiResponse(status = "200", content = @OpenApiContent(from = %s.class))
                        }
                    )
                    public static void update(Context ctx) {
                        long id = Long.parseLong(ctx.pathParam("id"));
                        %s entity = ctx.bodyAsClass(%s.class);
                        entity.setId(id);
                        repo.update(entity);
                        ctx.json(entity);
                    }
                    
                    @OpenApi(
                        summary = "Delete %s",
                        operationId = "delete%s",
                        path = "%s/{id}",
                        methods = HttpMethod.DELETE,
                        tags = {"%s"},
                        pathParams = {
                            @OpenApiParam(name = "id", type = Long.class, description = "The ID of the %s")
                        },
                        responses = {
                            @OpenApiResponse(status = "204")
                        }
                    )
                    public static void delete(Context ctx) {
                        long id = Long.parseLong(ctx.pathParam("id"));
                        repo.delete(id);
                        ctx.status(204);
                    }
                }                """.formatted(
                        packagePath, repoPackage, modelPackage, entityName,
                        entityName, entityName,
                        authLogic,
                        apiPath, entityName,
                        apiPath, entityName,
                        apiPath, entityName,
                        apiPath, entityName,
                        apiPath, entityName,
                        // getAll
                        entityName, entityName, apiPath, entityName, entityName,
                        // getOne
                        entityName, entityName, apiPath, entityName, entityName, entityName,
                        // create
                        entityName, entityName, apiPath, entityName, entityName, entityName,
                        entityName, entityName,
                        // update
                        entityName, entityName, apiPath, entityName, entityName, entityName, entityName,
                        entityName, entityName,
                        // delete
                        entityName, entityName, apiPath, entityName, entityName
                );
        write(outputDir, packagePath, entityName + "Controller.java", content);
    }

    private void generateClient(String tableName, String entityName, String outputDir, String basePackage, ScaffoldingOptions options) throws IOException {
        String packagePath = basePackage + ".client";
        String modelPackage = basePackage + ".model." + entityName;
        String lowerEntity = entityName.toLowerCase();

        String apiPath = options.getApiPrefix() + "/" + lowerEntity;

        String content = """
                package %s;
                
                import retrofit2.Call;
                import retrofit2.http.*;
                import java.util.List;
                import %s;
                
                public interface %sClient {
                    @GET("%s")
                    Call<List<%s>> findAll();
                    
                    @GET("%s/{id}")
                    Call<%s> findById(@Path("id") long id);
                    
                    @POST("%s")
                    Call<%s> create(@Body %s entity);
                    
                    @PUT("%s/{id}")
                    Call<%s> update(@Path("id") long id, @Body %s entity);
                    
                    @DELETE("%s/{id}")
                    Call<Void> delete(@Path("id") long id);
                }                """.formatted(
                        packagePath, modelPackage, entityName,
                        apiPath, entityName,
                        apiPath, entityName,
                        apiPath, entityName, entityName,
                        apiPath, entityName, entityName,
                        apiPath
                );
        write(outputDir, packagePath, entityName + "Client.java", content);
    }

    private void generateClientFactory(List<String> entityNames, String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".client";

        StringBuilder methods = new StringBuilder();

        for (String entity : entityNames) {
            String clientType = entity + "Client";
            String methodName = "get" + entity + "Client";
            methods.append("    public static ").append(clientType).append(" ").append(methodName).append("() {\n");
            methods.append("        if (retrofit == null) throw new IllegalStateException(\"ClientFactory not initialized\");\n");
            methods.append("        return retrofit.create(").append(clientType).append(".class);\n");
            methods.append("    }\n\n");
        }

        String content = """
                package %s;
                
                import retrofit2.Retrofit;
                import retrofit2.converter.jackson.JacksonConverterFactory;
                import okhttp3.OkHttpClient;
                import okhttp3.Request;
                
                public class ClientFactory {
                    private static Retrofit retrofit;
                    private static volatile String authToken;
                
                    public static void setAuthToken(String token) {
                        authToken = token;
                    }
                
                    public static void initialize(String baseUrl) {
                        OkHttpClient client = new OkHttpClient.Builder()
                            .addInterceptor(chain -> {
                                Request original = chain.request();
                                if (authToken == null) {
                                    return chain.proceed(original);
                                }
                                Request newReq = original.newBuilder()
                                    .header("Authorization", "Bearer " + authToken)
                                    .method(original.method(), original.body())
                                    .build();
                                return chain.proceed(newReq);
                            })
                            .build();
                    
                        retrofit = new Retrofit.Builder()
                                .baseUrl(baseUrl)
                                .client(client)
                                .addConverterFactory(JacksonConverterFactory.create())
                                .build();
                    }
                
                %s}
                """.formatted(packagePath, methods);

        write(outputDir, packagePath, "ClientFactory.java", content);
    }

    private void generateClientRepository(String entityName, String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".repo";
        String clientPackage = basePackage + ".client." + entityName + "Client";
        String factoryPackage = basePackage + ".client.ClientFactory";
        String modelPackage = basePackage + ".model." + entityName;
        String clientType = entityName + "Client";

        String content = """
                package %s;
                
                import %s;
                import %s;
                import %s;
                import java.io.IOException;
                import java.util.List;
                import retrofit2.Response;
                
                public class %sRepository {
                    private final %s api;
                    
                    public %sRepository() {
                        this.api = ClientFactory.get%s();
                    }
                    
                    public List<%s> findAll() {
                        try {
                            Response<List<%s>> response = api.findAll().execute();
                            if (!response.isSuccessful()) throw new RuntimeException("Failed to fetch all: " + response.code());
                            return response.body();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                    
                    public %s findById(long id) {
                        try {
                            Response<%s> response = api.findById(id).execute();
                            if (!response.isSuccessful()) throw new RuntimeException("Failed to fetch by id: " + response.code());
                            return response.body();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                    
                    public %s create(%s entity) {
                        try {
                            Response<%s> response = api.create(entity).execute();
                            if (!response.isSuccessful()) throw new RuntimeException("Failed to create: " + response.code());
                            return response.body();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                    
                    public %s update(%s entity) {
                         throw new UnsupportedOperationException("Implement update call passing ID explicitly");
                    }
                    
                    public %s update(long id, %s entity) {
                        try {
                            Response<%s> response = api.update(id, entity).execute();
                            if (!response.isSuccessful()) throw new RuntimeException("Failed to update: " + response.code());
                            return response.body();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                    
                    public void delete(long id) {
                        try {
                            Response<Void> response = api.delete(id).execute();
                            if (!response.isSuccessful()) throw new RuntimeException("Failed to delete: " + response.code());
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                }
                """.formatted(
                        packagePath, clientPackage, factoryPackage, modelPackage,
                        entityName, clientType,
                        entityName, entityName + "Client",
                        entityName, entityName,
                        entityName, entityName,
                        entityName, entityName,
                        entityName, entityName,
                        entityName, entityName,
                        entityName, entityName
                );
        write(outputDir, packagePath, entityName + "Repository.java", content);
    }

    private void generateJavaFxView(String entityName, List<ColumnInfo> columns, String outputDir, String basePackage) throws IOException {
        String packagePath = basePackage + ".view";
        String modelPackage = basePackage + ".model." + entityName;
        String controllerName = entityName + "Controller";

        // 1. Generate Controller Class
        String controllerContent = """
                package %s;

                import javafx.fxml.FXML;
                import javafx.scene.control.*;
                import net.ioze.components.table.AdvancedTable;
                import net.ioze.util.*;
                import %s;

                public class %s {

                    @FXML
                    private AdvancedTable<%s> table;

                    @FXML
                    private void initialize() {
                        table.autoGenerateColumns(%s.class);
                        table.setOnDoubleClickListener(this::showEditor);
                    }
                    
                    private void showEditor(%s entity) {
                        Dialog<ButtonType> dialog = new Dialog<>();
                        dialog.setTitle("Edit " + entity.toString());
                        dialog.setHeaderText("Editing details");
                        
                        var form = FormGenerator.createForm(entity);
                        ScrollPane scroll = new ScrollPane(form.getRenderer());
                        scroll.setFitToWidth(true);
                        scroll.setPrefSize(500, 400);
                        
                        dialog.getDialogPane().setContent(scroll);
                        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
                        
                        // Validate on OK
                        final Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
                        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
                            if (!form.getForm().isValid()) {
                                event.consume();
                                Toasts.error("Validation Error", "Please check the form fields.");
                            }
                        });
                        
                        dialog.showAndWait().ifPresent(type -> {
                            if (type == ButtonType.OK) {
                                form.save();
                                Toasts.success("Saved", "Record updated.");
                            }
                        });
                    }
                }
                """.formatted(
                        packagePath, modelPackage,
                        controllerName,
                        entityName,
                        entityName,
                        entityName
                );
        write(outputDir, packagePath, controllerName + ".java", controllerContent);

        // 2. Generate FXML
        String fxmlContent = """
                <?xml version="1.0" encoding="UTF-8"?>

                <?import javafx.scene.layout.*?>
                <?import net.ioze.components.table.AdvancedTable?>

                <AnchorPane xmlns="http://javafx.com/javafx" xmlns:fx="http://javafx.com/fxml" fx:controller="%s.%s">
                    <children>
                        <AdvancedTable fx:id="table" AnchorPane.topAnchor="0.0" AnchorPane.bottomAnchor="0.0" AnchorPane.leftAnchor="0.0" AnchorPane.rightAnchor="0.0" />
                    </children>
                </AnchorPane>
                """.formatted(packagePath, controllerName);

        // Determine Resources Directory
        String resourceDir = outputDir.replace("src/main/java", "src/main/resources")
                                      .replace("src\\main\\java", "src\\main\\resources");
        if (resourceDir.equals(outputDir) && outputDir.endsWith("java")) {
             resourceDir = outputDir.substring(0, outputDir.length() - 4) + "resources";
        }

        write(resourceDir, packagePath, entityName + "View.fxml", fxmlContent);
    }

    private void write(String rootDir, String packagePath, String fileName, String content) throws IOException {
        Path dir = Path.of(rootDir, packagePath.replace('.', '/'));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(fileName), content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private String singularize(String word) {
        if (word == null || word.isEmpty()) return word;
        if (word.endsWith("ies")) {
            return word.substring(0, word.length() - 3) + "y";
        }
        if ((word.endsWith("s") || word.endsWith("es") ) && !word.endsWith("ss")) {
            return word.substring(0, word.length() - 1);
        }
        return word;
    }

    private String toPascalCase(String str) {
        StringBuilder sb = new StringBuilder();
        boolean up = true;
        for (char c : str.toLowerCase().toCharArray()) {
            if (c == '_' || c == '-') {
                up = true;
            } else if (up) {
                sb.append(Character.toUpperCase(c));
                up = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String toCamelCase(String str) {
        String pascal = toPascalCase(str);
        return Character.toLowerCase(pascal.charAt(0)) + pascal.substring(1);
    }

    record ColumnInfo(String name, String type) {}
}
