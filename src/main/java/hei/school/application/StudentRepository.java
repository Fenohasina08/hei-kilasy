package hei.school.application;

import java.util.Optional;

import hei.school.domain.Student;

/** Port: how the application reads a student. */
public interface StudentRepository {

    Optional<Student> findById(long id);
}
