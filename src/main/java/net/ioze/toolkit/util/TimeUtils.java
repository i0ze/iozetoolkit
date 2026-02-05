package net.ioze.toolkit.util;

import java.time.LocalDateTime;

/**
 * Utilities for Date and Time operations.
 */
public class TimeUtils {

    /**
     * Private constructor to prevent instantiation.
     */
    private TimeUtils() {}

    /**
     * Checks if two time ranges overlap.
     * The ranges are considered [start, end).
     *
     * @param start1 Start of first range.
     * @param end1   End of first range.
     * @param start2 Start of second range.
     * @param end2   End of second range.
     * @return True if they overlap, false otherwise.
     */
    public static boolean isOverlapping(LocalDateTime start1, LocalDateTime end1, LocalDateTime start2, LocalDateTime end2) {
        return start1.isBefore(end2) && start2.isBefore(end1);
    }

    /**
     * Calculates the next service date based on an interval.
     *
     * @param lastDate       The date of the last service.
     * @param intervalMonths The interval in months.
     * @return The calculated next service date.
     */
    public static LocalDateTime calculateNextService(LocalDateTime lastDate, int intervalMonths) {
        return lastDate.plusMonths(intervalMonths);
    }
}
