package net.ioze.toolkit.demo;

import net.ioze.toolkit.util.DataImporter;
import net.ioze.toolkit.util.FakeDataGenerator;
import net.ioze.toolkit.util.SourceParser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Импорт, объединяющий простоту DataImporter и целостность данных.
 * Без создания лишних классов (Entity) и без ручного SQL.
 */
public class SimpleHolisticImport {

    private static final String DB_URL = "jdbc:postgresql://localhost:5432/vending";
    private static final String DB_USER = "milkin";
    private static final String DB_PASS = "";

    public static void main(String[] args) {
        System.out.println("Starting Simple Holistic Import...");

        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS)) {
            conn.setAutoCommit(false);
            
            // 0. Очистка (опционально, для теста)
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("TRUNCATE stuff, machines, products, models, roles, statuses, manufacturers, countries, payment_methods, payment_types CASCADE");
            }

            DataImporter importer = new DataImporter();
            FakeDataGenerator faker = new FakeDataGenerator();

            // ==========================================
            // 1. ИМПОРТ ПОЛЬЗОВАТЕЛЕЙ
            // ==========================================
            System.out.println("Importing Users...");
            File usersDir = new File("/Users/milkin/Downloads/КЗ_сессии_и ресурсы/Сессия 1/Import/users");
            List<File> userFiles = Files.walk(usersDir.toPath())
                    .filter(p -> p.toString().endsWith(".json"))
                    .map(Path::toFile)
                    .collect(Collectors.toList());
            
            List<Map<String, Object>> usersData = SourceParser.parse(userFiles);

            DataImporter.ImportConfig userConfig = new DataImporter.ImportConfig();
            userConfig.addMapping("full_name", "fio")
                      .addMapping("email", "email")
                      .addDictionary("role_id", "roles", "name", "role"); // Авто-создание ролей

            importer.importData(conn, "stuff", usersData, userConfig);
            
            // ==========================================
            // 2. ИМПОРТ ПРОДУКТОВ
            // ==========================================
            System.out.println("Importing Products...");
            List<Map<String, Object>> productsData = SourceParser.parse(new File("/Users/milkin/Downloads/КЗ_сессии_и ресурсы/Сессия 1/Import/products.json"));
            productsData = productsData.stream()
                    .peek(a -> a.put("best_buyer", faker.generateName())).toList();
            DataImporter.ImportConfig prodConfig = new DataImporter.ImportConfig();
            prodConfig.addMapping("name", "name")
                      .addMapping("description", "description")
                      .addMapping("price", "price")
                      .addMapping("quantity_available", "in_stock")
                      .addMapping("min_stock", "minimal_stock")
                      .addMapping("sales_trend", "wants_buy");

            importer.importData(conn, "products", productsData, prodConfig);

            // ==========================================
            // 3. ПОДГОТОВКА И ИМПОРТ МАШИН (Самое интересное)
            // ==========================================
            System.out.println("Preparing Machines...");
            
            // А. Грузим сырые машины
            List<Map<String, Object>> machinesData = SourceParser.parse(new File("/Users/milkin/Downloads/КЗ_сессии_и ресурсы/Сессия 1/Import/vending_machines.csv"));
            
            // Б. Грузим логи обслуживания для поиска инженера и даты
            List<Map<String, Object>> maintLogs = SourceParser.parse(new File("/Users/milkin/Downloads/КЗ_сессии_и ресурсы/Сессия 1/Import/maintenance.xlsx"));
            
            // В. Создаем индекс логов: MachineUUID -> Последний Лог
            Map<String, Map<String, Object>> lastLogMap = new HashMap<>();
            for (Map<String, Object> log : maintLogs) {
                String mid = (String) log.get("vending_machine_id");
                if (mid != null) {
                    // Упрощенно перезаписываем, считая, что порядок в файле хронологический или нам не важно
                    // (Для идеала можно сравнивать date)
                    lastLogMap.put(mid, log);
                }
            }

            // Г. Обогащаем (Enrich) данные машин в памяти
            for (Map<String, Object> m : machinesData) {
                String uuid = (String) m.get("id");

                // 1. Заполняем пропуски
                if (!m.containsKey("inventory_number")) {
                    m.put("inventory_number", "INV-" + faker.generateString(6));
                }
                
                // 2. Парсим дату производства из CSV
                if (m.get("install_date") != null && m.get("install_date").toString().length() >= 10) {
                     String dateStr = m.get("install_date").toString().substring(0, 10);
                     m.put("production_date", java.sql.Date.valueOf(dateStr));
                } else {
                     m.put("production_date", java.sql.Date.valueOf(LocalDate.now().minusYears(1)));
                }

                // 3. Извлекаем страну и производителя из названия/локации (простая логика)
                String model = (String) m.get("model");
                if (model != null) m.put("manufacturer_temp", model.split(" ")[0]);
                
                String loc = (String) m.get("location");
                m.put("country_temp", (loc != null && loc.contains("Москва")) ? "Russia" : "Russia");

                // 4. ЦЕЛОСТНОСТЬ: Подтягиваем Инженера и Дату проверки из Excel
                if (lastLogMap.containsKey(uuid)) {
                    Map<String, Object> log = lastLogMap.get(uuid);
                    
                    // Инженер
                    m.put("check_user_temp", log.get("full_name")); 
                    
                    // Дата (Excel date -> SQL Date)
                    if (log.get("date") instanceof Number) {
                        double d = ((Number) log.get("date")).doubleValue();
                        long millis = (long) ((d - 25569) * 86400 * 1000);
                        m.put("last_check", new java.sql.Date(millis));
                    }
                } else {
                    // Если лога нет, берем менеджера из CSV
                    m.put("check_user_temp", m.get("manager"));
                }
            }

            // Д. Импортируем готовые данные
            DataImporter.ImportConfig machineConfig = new DataImporter.ImportConfig();
            machineConfig.addMapping("serial_number", "serial_number")
                         .addMapping("inventory_number", "inventory_number")
                         .addMapping("production_date", "production_date")
                         .addMapping("last_check", "last_check")
                         
                         // Словари (Foreign Keys)
                         .addDictionary("model_id", "models", "name", "model")
                         .addDictionary("status_id", "statuses", "name", "status")
                         .addDictionary("payment_type_id", "payment_methods", "name", "payment_type")
                         
                         // Наши вычисленные поля
                         .addDictionary("manufacturer_id", "manufacturers", "name", "manufacturer_temp")
                         .addDictionary("country_id", "countries", "name", "country_temp")
                         
                         // Самое важное: ищем пользователя (Инженера или Менеджера) по имени
                         .addDictionary("check_user_id", "stuff", "fio", "check_user_temp");

            importer.importData(conn, "machines", machinesData, machineConfig);
            
            System.out.println("Import Complete!");
            conn.commit();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
