package net.ioze.toolkit.fx;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExportUtilsTest {

    @Data
    static class User {
        private String name;
        private int age;

        public User(String name, int age) {
            this.name = name;
            this.age = age;
        }
    }

    @Test
    void toCsv(@TempDir Path tempDir) {
        File file = tempDir.resolve("users.csv").toFile();
        List<User> users = List.of(new User("Alice", 30), new User("Bob", 25));

        ExportUtils.toCsv(users, file);

        assertThat(file).exists();
        assertThat(file).content().contains("name,age").contains("Alice,30").contains("Bob,25");
    }

    @Test
    void toHtml(@TempDir Path tempDir) {
        File file = tempDir.resolve("users.html").toFile();
        List<User> users = List.of(new User("Alice", 30));

        ExportUtils.toHtml(users, file);

        assertThat(file).exists();
        assertThat(file).content().contains("<html>").contains("<th>name</th>").contains("<td>Alice</td>");
    }

    @Test
    void toPdf(@TempDir Path tempDir) {
        File file = tempDir.resolve("users.pdf").toFile();
        List<User> users = List.of(new User("Alice", 30));

        ExportUtils.toPdf(users, file);

        assertThat(file).exists();
        assertThat(file.length()).isGreaterThan(0);
    }
}
