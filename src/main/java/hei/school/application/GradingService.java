package hei.school.application;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import hei.school.domain.Grade;
import hei.school.domain.Submission;

/** Grading, for the teachers. Knows neither the database nor the mail server, only abstractions. */
@Service
public class GradingService {

    private final SubmissionRepository submissions;
    private final GradeNotifier notifier;

    public GradingService(SubmissionRepository submissions, GradeNotifier notifier) {
        this.submissions = submissions;
        this.notifier = notifier;
    }

    public Submission grade(Submission submission, BigDecimal points, String feedback) {
        if (points.signum() < 0 || points.compareTo(submission.maxPoints()) > 0) {
            throw new IllegalArgumentException(
                    "Les points doivent être entre 0 et " + submission.maxPoints().doubleValue());
        }
        Submission graded = submission.gradedWith(points, feedback);
        submissions.saveGrade(graded);

        notifier.gradePublished(graded.student(),
                new Grade(graded.grade().doubleValue(), graded.isLate(), graded.exerciseTitle(), feedback));
        return graded;
    }
}
