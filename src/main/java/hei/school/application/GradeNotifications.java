package hei.school.application;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import hei.school.domain.Grade;
import hei.school.domain.Student;

/**
 * Sends a published grade through every available notifier.
 * It is a notifier itself: grading does not know how many channels exist.
 * The grade is already saved at this point: a non-critical notifier must never undo or hide it.
 */
@Service
@Primary
public class GradeNotifications implements GradeNotifier {

    private static final Logger log = LoggerFactory.getLogger(GradeNotifications.class);

    private final List<GradeNotifier> notifiers;

    public GradeNotifications(List<GradeNotifier> notifiers) {
        this.notifiers = notifiers;
    }

    @Override
    public void gradePublished(Student student, Grade grade) {
        for (GradeNotifier notifier : notifiers) {
            try {
                notifier.gradePublished(student, grade);
            } catch (RuntimeException e) {
                if (notifier.isCritical()) {
                    throw e;
                }
                log.warn("Notification {} failed for {}: {}",
                        notifier.getClass().getSimpleName(), student.email(), e.getMessage());
            }
        }
    }
}
