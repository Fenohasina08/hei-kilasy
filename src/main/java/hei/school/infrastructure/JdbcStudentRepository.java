package hei.school.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import hei.school.application.StudentRepository;
import hei.school.domain.Student;

/** Adapter: students in PostgreSQL through JDBC. */
@Repository
public class JdbcStudentRepository implements StudentRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcStudentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    static Student toStudent(ResultSet rs, String idColumn) throws SQLException {
        return new Student(rs.getLong(idColumn), rs.getString("reference"), rs.getString("full_name"),
                rs.getString("email"), rs.getString("phone"), rs.getString("cohort"));
    }

    @Override
    public Optional<Student> findById(long id) {
        return jdbcTemplate.query("SELECT * FROM student WHERE id = ?", (rs, i) -> toStudent(rs, "id"), id)
                .stream().findFirst();
    }
}
