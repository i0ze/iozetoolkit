package net.ioze.toolkit.util;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;

class TimeUtilsTest {

    @Test
    void isOverlapping() {
        LocalDateTime start1 = LocalDateTime.of(2023, 1, 1, 10, 0);
        LocalDateTime end1 = LocalDateTime.of(2023, 1, 1, 12, 0);
        
        // Overlap
        LocalDateTime start2 = LocalDateTime.of(2023, 1, 1, 11, 0);
        LocalDateTime end2 = LocalDateTime.of(2023, 1, 1, 13, 0);
        assertThat(TimeUtils.isOverlapping(start1, end1, start2, end2)).isTrue();

        // No overlap
        LocalDateTime start3 = LocalDateTime.of(2023, 1, 1, 12, 0);
        LocalDateTime end3 = LocalDateTime.of(2023, 1, 1, 14, 0);
        assertThat(TimeUtils.isOverlapping(start1, end1, start3, end3)).isFalse(); // Touching is usually not overlapping in strict sense, check impl
        
        // Implementation check: start1 < end2 && start2 < end1
        // Case 3: 10:00 < 14:00 (True) && 12:00 < 12:00 (False) -> False. Correct.
    }

    @Test
    void calculateNextService() {
        LocalDateTime last = LocalDateTime.of(2023, 1, 15, 10, 0);
        LocalDateTime next = TimeUtils.calculateNextService(last, 6);
        
        assertThat(next).isEqualTo(LocalDateTime.of(2023, 7, 15, 10, 0));
    }
}
