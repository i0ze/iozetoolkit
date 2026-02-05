package net.ioze.toolkit.fx;

import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;

/**
 * Utilities for exporting data to various formats.
 * Uses reflection to dynamically extract fields from objects.
 */
public class ExportUtils {

    /**
     * Private constructor to prevent instantiation.
     */
    private ExportUtils() {}

    /**
     * Exports a list of objects to a CSV file.
     *
     * @param data The list of objects.
     * @param file The output file.
     * @param <T>  The type of objects.
     */
    public static <T> void toCsv(List<T> data, File file) {
        if (data.isEmpty()) return;
        
        try (FileWriter writer = new FileWriter(file)) {
            Class<?> clazz = data.get(0).getClass();
            Field[] fields = clazz.getDeclaredFields();
            
            // Header
            for (int i = 0; i < fields.length; i++) {
                writer.write(fields[i].getName() + (i == fields.length - 1 ? "" : ","));
            }
            writer.write("\n");
            
            // Data
            for (T item : data) {
                for (int i = 0; i < fields.length; i++) {
                    fields[i].setAccessible(true);
                    Object val = fields[i].get(item);
                    writer.write((val != null ? val.toString() : "") + (i == fields.length - 1 ? "" : ","));
                }
                writer.write("\n");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Exports a list of objects to an HTML file (simple table).
     *
     * @param data The list of objects.
     * @param file The output file.
     * @param <T>  The type of objects.
     */
    public static <T> void toHtml(List<T> data, File file) {
        if (data.isEmpty()) return;
        
        try (FileWriter writer = new FileWriter(file)) {
            writer.write("<html><body><table border='1'>");
            
            Class<?> clazz = data.get(0).getClass();
            Field[] fields = clazz.getDeclaredFields();
            
            // Header
            writer.write("<tr>");
            for (Field field : fields) {
                writer.write("<th>" + field.getName() + "</th>");
            }
            writer.write("</tr>");
            
            // Data
            for (T item : data) {
                writer.write("<tr>");
                for (Field field : fields) {
                    field.setAccessible(true);
                    Object val = field.get(item);
                    writer.write("<td>" + (val != null ? val.toString() : "") + "</td>");
                }
                writer.write("</tr>");
            }
            
            writer.write("</table></body></html>");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Exports a list of objects to a PDF file.
     *
     * @param data The list of objects.
     * @param file The output file.
     * @param <T>  The type of objects.
     */
    public static <T> void toPdf(List<T> data, File file) {
        if (data.isEmpty()) return;
        
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, new FileOutputStream(file));
            document.open();
            
            Class<?> clazz = data.get(0).getClass();
            Field[] fields = clazz.getDeclaredFields();
            
            for (T item : data) {
                StringBuilder line = new StringBuilder();
                for (Field field : fields) {
                    field.setAccessible(true);
                    Object val = field.get(item);
                    line.append(field.getName()).append(": ").append(val).append(" | ");
                }
                document.add(new Paragraph(line.toString()));
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            document.close();
        }
    }
}
