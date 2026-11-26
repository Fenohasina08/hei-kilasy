package hei.school.application;

import java.time.LocalDateTime;
import java.util.Optional;

import hei.school.domain.Submission;

/** Port: what submitting and grading need from submissions. */
public interface SubmissionRepository {

    Optional<Submission> findById(long id);

    boolean exists(long exerciseId, long studentId);

    long create(long exerciseId, long studentId, String content, String repoUrl, LocalDateTime submittedAt);

    void saveGrade(Submission graded);
}
