package hei.school.application;

import java.util.List;

import hei.school.domain.Submission;

/** Port: the only thing the grades export needs from submissions. */
public interface ExportedSubmissions {

    /** Ordered by student name, then deadline. */
    List<Submission> findAll();
}
