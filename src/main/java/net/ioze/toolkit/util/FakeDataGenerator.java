package net.ioze.toolkit.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Module for generating abstract/fake data.
 */
public class FakeDataGenerator {

    /**
     * Default constructor.
     */
    public FakeDataGenerator() {}

    private static final Random random = new Random();

    private static final String[] FIRST_NAMES = {
        "Ivan", "Petr", "Sergey", "Anna", "Maria", "Elena", "Dmitry", "Olga"
    };
    
    private static final String[] LAST_NAMES = {
        "Ivanov", "Petrov", "Sidorov", "Smirnov", "Kuznetsov", "Popov", "Vasiliev"
    };

    private static final String[] CITIES = {
        "Moscow", "Saint Petersburg", "Novosibirsk", "Yekaterinburg", "Kazan"
    };

    private static final String[] STREETS = {
        "Lenina", "Pushkina", "Mira", "Sovetskaya", "Gagarina"
    };

    /**
     * Generates a random full name (FIO).
     * @return A random full name in "Last First Patronymic" format.
     */
    public String generateName() {
        return LAST_NAMES[random.nextInt(LAST_NAMES.length)] + " " + 
               FIRST_NAMES[random.nextInt(FIRST_NAMES.length)] + " " + 
               (random.nextBoolean() ? "Ivanovich" : "Petrovna"); // Simplified patronymic
    }

    /**
     * Generates a random email based on a name.
     * @param name The name to base the email on.
     * @return A generated email address.
     */
    public String generateEmail(String name) {
        String slug = name.toLowerCase().replaceAll("\\s+", ".");
        return slug + "@example.com";
    }

    /**
     * Generates a random phone number.
     * @return A random Russian-style phone number.
     */
    public String generatePhone() {
        return "+7" + (900 + random.nextInt(100)) + String.format("%07d", random.nextInt(10000000));
    }

    /**
     * Generates a random address.
     * @return A random address string.
     */
    public String generateAddress() {
        return CITIES[random.nextInt(CITIES.length)] + ", " + 
               STREETS[random.nextInt(STREETS.length)] + " st., " + 
               (random.nextInt(100) + 1);
    }

    /**
     * Generates a random integer between min and max.
     * @param min Minimum value (inclusive).
     * @param max Maximum value (inclusive).
     * @return A random integer.
     */
    public int generateInt(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    /**
     * Generates a random double.
     * @param min Minimum value.
     * @param max Maximum value.
     * @return A random double.
     */
    public double generateDouble(double min, double max) {
        return ThreadLocalRandom.current().nextDouble(min, max);
    }

    /**
     * Generates a random past date.
     * @param maxDaysAgo Maximum number of days in the past.
     * @return A random LocalDate.
     */
    public LocalDate generatePastDate(int maxDaysAgo) {
        return LocalDate.now().minusDays(random.nextInt(maxDaysAgo));
    }

    /**
     * Generates a random alphanumeric string.
     * @param length Length of the string.
     * @return A random string.
     */
    public String generateString(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}