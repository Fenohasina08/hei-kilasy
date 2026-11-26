package hei.school.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** A day, valid until its end. */
public record FixedDeadline(LocalDate deadline) implements SubmissionWindow {

    @Override
    public boolean isLate(LocalDateTime submittedAt) {
        return submittedAt.toLocalDate().isAfter(deadline);
    }

    /** Number of started days after the deadline day, 0 when on time. */
    public long daysLate(LocalDateTime submittedAt) {
        return isLate(submittedAt) ? ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate()) : 0;
    }
}
