package net.ioze.toolkit.util;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExcelHelperTest {

    @Test
    void readCsv() {
        File file = new File("src/test/resources/test.csv");
        List<Map<String, String>> data = ExcelHelper.read(file);

        assertThat(data).hasSize(3);
        assertThat(data.get(0)).containsEntry("Name", "Alice").containsEntry("Age", "30");
        assertThat(data.get(1)).containsEntry("Name", "Bob");
    }

    @Test
    void readExcel(@TempDir Path tempDir) throws Exception {
        File file = tempDir.resolve("test.xlsx").toFile();
        
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Product");
            header.createCell(1).setCellValue("Price");

            Row row1 = sheet.createRow(1);
            row1.createCell(0).setCellValue("Laptop");
            row1.createCell(1).setCellValue(1000.0);

            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }
        }

        List<Map<String, String>> data = ExcelHelper.read(file);
        
        assertThat(data).hasSize(1);
        assertThat(data.get(0)).containsEntry("Product", "Laptop").containsEntry("Price", "1000.0");
    }
}
