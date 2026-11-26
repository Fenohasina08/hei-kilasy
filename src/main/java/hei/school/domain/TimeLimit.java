package hei.school.domain;

import java.time.Duration;
import java.time.LocalDateTime;

/** A duration counted from the moment the student starts. */
public record TimeLimit(LocalDateTime startedAt, Duration limit) implements SubmissionWindow {

    @Override
    public boolean isLate(LocalDateTime submittedAt) {
        return submittedAt.isAfter(endsAt());
    }

    public LocalDateTime endsAt() {
        return startedAt.plus(limit);
    }
}
