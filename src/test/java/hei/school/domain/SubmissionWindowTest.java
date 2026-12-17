package hei.school.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import hei.school.Exercise;

/** Each window is tested alone, with simple dates. */
class SubmissionWindowTest {

    private static final LocalDate DEADLINE = LocalDate.of(2026, 11, 10);
    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 10, 9, 0);

    @Test
    void fixedDeadlineIsValidUntilTheEndOfTheDay() {
        SubmissionWindow window = new FixedDeadline(DEADLINE);
        assertFalse(window.isLate(LocalDateTime.of(2026, 11, 10, 23, 59, 59)));
        assertTrue(window.isLate(LocalDateTime.of(2026, 11, 11, 0, 0)));
    }

    @Test
    void daysLateCountsStartedDays() {
        FixedDeadline window = new FixedDeadline(DEADLINE);
        assertEquals(0, window.daysLate(START));
        assertEquals(1, window.daysLate(LocalDateTime.of(2026, 11, 11, 2, 0)));
        assertEquals(3, window.daysLate(LocalDateTime.of(2026, 11, 13, 10, 0)));
    }

    @Test
    void timeLimitIsCountedFromTheStart() {
        SubmissionWindow window = new TimeLimit(START, Duration.ofMinutes(30));
        assertFalse(window.isLate(START.plusMinutes(30)));
        assertTrue(window.isLate(START.plusMinutes(31)));
    }

    @Test
    void anExerciseCanHaveBothWindows() {
        Exercise exercise = new Exercise();
        exercise.setDeadline(DEADLINE);
        exercise.setDurationMinutes(30);
        assertTrue(exercise.timeLimit(START).isLate(START.plusHours(1)));
        assertFalse(exercise.isLate(START.plusHours(1)));
        assertTrue(exercise.isLate(START.plusDays(1)));
    }

    @Test
    void anExerciseWithoutDeadlineIsNeverLate() {
        Exercise exercise = new Exercise();
        exercise.setDurationMinutes(30);
        assertFalse(exercise.isLate(START.plusYears(4)));
    }
}
