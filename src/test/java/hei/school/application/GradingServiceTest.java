package hei.school.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import hei.school.domain.FixedDeadline;
import hei.school.domain.Grade;
import hei.school.domain.Student;
import hei.school.domain.Submission;

/** Grading alone, without database nor mail server. */
class GradingServiceTest {

    private static final Student ALICE =
            new Student(1L, "STD24001", "Alice", "alice@etu.kilasy.test", "+261 34 00 000 01", "L3-A");
    private static final Submission TWO_HOURS_LATE = new Submission(5L, 1L, "Tri à bulles", new BigDecimal("20"),
            new FixedDeadline(LocalDate.of(2026, 11, 10)), ALICE, "code", null,
            LocalDateTime.of(2026, 11, 11, 2, 0), null, null);

    private final RecordingNotifier notifier = new RecordingNotifier();
    private final RecordingSubmissions submissions = new RecordingSubmissions();
    private final GradingService grading = new GradingService(submissions, notifier);

    @Test
    void gradingSavesTheGradeAndNotifiesTheStudent() {
        Submission graded = grading.grade(TWO_HOURS_LATE, new BigDecimal("16"), "Bien");

        assertEquals(new BigDecimal("14.4"), graded.grade());
        assertEquals(List.of(graded), submissions.saved);
        assertEquals(List.of(new Grade(14.4, true, "Tri à bulles", "Bien")), notifier.published);
    }

    @Test
    void pointsOutsideTheScaleAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> grading.grade(TWO_HOURS_LATE, new BigDecimal("-1"), null));
        assertThrows(IllegalArgumentException.class, () -> grading.grade(TWO_HOURS_LATE, new BigDecimal("21"), null));
        assertTrue(submissions.saved.isEmpty());
        assertTrue(notifier.published.isEmpty());
    }

    private static class RecordingNotifier implements GradeNotifier {
        final List<Grade> published = new ArrayList<>();

        @Override
        public void gradePublished(Student student, Grade grade) {
            published.add(grade);
        }
    }

    private static class RecordingSubmissions implements SubmissionRepository {
        final List<Submission> saved = new ArrayList<>();

        @Override
        public void saveGrade(Submission graded) {
            saved.add(graded);
        }

        @Override
        public Optional<Submission> findById(long id) {
            return Optional.empty();
        }

        @Override
        public boolean exists(long exerciseId, long studentId) {
            return false;
        }

        @Override
        public long create(long exerciseId, long studentId, String content, String repoUrl, LocalDateTime submittedAt) {
            return 1;
        }
    }
}
