package hei.school.domain;

import java.time.LocalDateTime;

/** When an exercise can be submitted. A new kind of window is a new class. */
public interface SubmissionWindow {

    boolean isLate(LocalDateTime submittedAt);
}
