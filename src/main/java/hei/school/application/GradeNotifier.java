package hei.school.application;

import hei.school.domain.Grade;
import hei.school.domain.Student;

/**
 * Port: a way to tell a student that a grade is published (email, SMS, WhatsApp...).
 * Defined by the grading code, in its own words. It never depends on a provider.
 */
public interface GradeNotifier {

    void gradePublished(Student student, Grade grade);

    /** When true, a failure of this notifier is propagated. Otherwise it is logged and ignored. */
    default boolean isCritical() {
        return false;
    }
}
