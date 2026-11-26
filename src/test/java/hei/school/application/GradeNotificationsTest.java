package hei.school.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import hei.school.domain.Grade;
import hei.school.domain.Student;

class GradeNotificationsTest {

    private static final Student ALICE =
            new Student(1L, "STD24001", "Alice Rakoto", "alice@etu.kilasy.test", "+261 34 00 000 01", "L3-A");
    private static final Grade GRADE = new Grade(14.4, true, "Tri à bulles", null);

    private static GradeNotifier failing() {
        return (student, grade) -> {
            throw new IllegalStateException("provider outage");
        };
    }

    @Test
    void failingNonCriticalNotifierDoesNotBreakGrading() {
        List<Grade> sent = new ArrayList<>();
        GradeNotifications notifications = new GradeNotifications(List.of(failing(), (student, grade) -> sent.add(grade)));

        notifications.gradePublished(ALICE, GRADE);

        assertEquals(List.of(GRADE), sent);
    }

    @Test
    void failingCriticalNotifierIsPropagated() {
        GradeNotifier critical = new GradeNotifier() {
            @Override
            public void gradePublished(Student student, Grade grade) {
                throw new IllegalStateException("mail server unavailable");
            }

            @Override
            public boolean isCritical() {
                return true;
            }
        };

        assertThrows(IllegalStateException.class, () -> new GradeNotifications(List.of(critical)).gradePublished(ALICE, GRADE));
    }
}
