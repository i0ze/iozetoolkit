# IOZE Toolkit

Библиотека утилит и генераторов кода для ускорения разработки Java Backend и JavaFX приложений.

## 🛠 Установка

Сборка и установка в локальный репозиторий:
```bash
mvn clean install
```

Подключение в `pom.xml` вашего проекта:
```xml
<dependency>
    <groupId>net.ioze</groupId>
    <artifactId>toolkit</artifactId>
    <version>1.1.0</version>
</dependency>
```

---

## 🚀 Scaffolder (Генератор кода)

Инструмент для автоматической генерации Backend-слоя (Model, Repository, Controller, Client) и UI.

### Возможности
*   **Гибкая настройка:** Префикс API (например `/api/v1`) и поддержка JWT авторизации.
*   **Client Factory:** Автоматическая поддержка Bearer-токенов.
*   **JavaFX:** Генерация FXML и Controller с использованием библиотеки `iozefx`.

### Как использовать
Создайте класс-генератор в вашем проекте:

```java
import net.ioze.toolkit.scaffold.Scaffolder;
import java.util.EnumSet;

public class CodeGen {
    public static void main(String[] args) {
        Scaffolder scaffolder = new Scaffolder();
        
        Scaffolder.ScaffoldingOptions options = new Scaffolder.ScaffoldingOptions()
            .setApiPrefix("/api/v1")  // Префикс для всех эндпоинтов
            .setEnableJwtAuth(true);  // Включить защиту эндпоинтов и генерацию Middleware
        
        scaffolder.generate(
            "jdbc:postgresql://localhost:5432/mydb", 
            "postgres", "password", 
            "src/main/java", 
            "com.mycompany.app",
            EnumSet.allOf(Scaffolder.Component.class),
            options
        );
    }
}
```

---

## 🔐 Авторизация и Клиент (ClientFactory)

При включенной опции `enableJwtAuth`, генератор создает:
1.  **AuthMiddleware** на сервере (защищает все маршруты в Controller).
2.  **ClientFactory** с поддержкой токенов.

### Использование клиента

```java
// 1. Инициализация (обычно при старте приложения)
ClientFactory.initialize("http://localhost:8080");

// 2. Логин (пример)
String token = loginService.login("user", "pass");

// 3. Установка токена (после успешного логина)
ClientFactory.setAuthToken(token);

// Теперь все запросы через клиенты будут содержать заголовок "Authorization: Bearer <token>"
UserClient client = ClientFactory.getUserClient();
List<User> users = client.findAll().execute().body();
```

---

## 💾 Гайд: Где хранить токен?

Чтобы пользователь не вводил пароль каждый раз, токен нужно сохранить.

### Desktop (JavaFX)
Используйте `java.util.prefs.Preferences` (кроссплатформенно: реестр Windows, plist macOS).

**Сохранение:**
```java
import java.util.prefs.Preferences;

Preferences prefs = Preferences.userNodeForPackage(MyApp.class);
prefs.put("auth_token", token);
```

**Загрузка (при старте):**
```java
String savedToken = prefs.get("auth_token", null);
if (savedToken != null) {
    ClientFactory.setAuthToken(savedToken);
    // Можно проверить валидность токена запросом к API
}
```

### Android
Используйте **EncryptedSharedPreferences** (библиотека Jetpack Security) для безопасного хранения.

**build.gradle:**
```groovy
implementation "androidx.security:security-crypto:1.1.0-alpha06"
```

**Использование:**
```java
MasterKey masterKey = new MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build();

SharedPreferences sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secret_shared_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
);

// Сохранение
sharedPreferences.edit().putString("auth_token", token).apply();

// Загрузка
String token = sharedPreferences.getString("auth_token", null);
```

---

## 📂 DataImporter & SourceParser

Инструменты для импорта данных из файлов (JSON, CSV, Excel).

```java
// Чтение
List<Map<String, String>> data = SourceParser.parse(new File("data.xlsx"));

// Конфигурация импорта
DataImporter.ImportConfig config = new DataImporter.ImportConfig()
    .addMapping("Product Name", "name")
    .addDictionary("category_id", "categories", "name", "Category");

// Импорт в БД
new DataImporter().importData(connection, "products", data, config);
```
