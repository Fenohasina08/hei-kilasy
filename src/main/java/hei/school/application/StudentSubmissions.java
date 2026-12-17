package hei.school.application;

import java.util.List;

import hei.school.domain.Submission;

/** Port: the only thing the grade transcript needs from submissions. */
public interface StudentSubmissions {

    List<Submission> findByStudent(long studentId);
}
