package hei.school.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** The work a student handed in for an exercise. Not graded yet when rawPoints is null, no deadline when it is null. */
public record Submission(Long id, Long exerciseId, String exerciseTitle, BigDecimal maxPoints,
                         FixedDeadline deadline, Student student, String content, String repoUrl,
                         LocalDateTime submittedAt, BigDecimal rawPoints, String feedback) {

    public boolean isLate() {
        return deadline != null && deadline.isLate(submittedAt);
    }

    public boolean isGraded() {
        return rawPoints != null;
    }

    /** Grade out of 20, late penalty included. Only for a graded submission. */
    public BigDecimal grade() {
        return GradeRules.penalizedGrade(rawPoints, maxPoints, deadline == null ? 0 : deadline.daysLate(submittedAt));
    }

    public Submission gradedWith(BigDecimal points, String newFeedback) {
        return new Submission(id, exerciseId, exerciseTitle, maxPoints, deadline, student, content, repoUrl,
                submittedAt, points, newFeedback);
    }
}
