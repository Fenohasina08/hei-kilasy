package hei.school.infrastructure;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import hei.school.application.ExportedSubmissions;
import hei.school.application.StudentSubmissions;
import hei.school.application.SubmissionRepository;
import hei.school.domain.FixedDeadline;
import hei.school.domain.Submission;

/** Adapter: one class for three small interfaces, each client only sees the one it needs. */
@Repository
public class JdbcSubmissionRepository implements SubmissionRepository, StudentSubmissions, ExportedSubmissions {

    private static final String SELECT =
            "SELECT s.*, e.title, e.max_points, e.deadline, "
                    + "st.reference, st.full_name, st.email, st.phone, st.cohort "
                    + "FROM submission s JOIN exercise e ON e.id = s.exercise_id JOIN student st ON st.id = s.student_id ";

    private static final RowMapper<Submission> MAPPER = (rs, i) -> new Submission(
            rs.getLong("id"),
            rs.getLong("exercise_id"),
            rs.getString("title"),
            rs.getBigDecimal("max_points"),
            toDeadline(rs.getObject("deadline", LocalDate.class)),
            JdbcStudentRepository.toStudent(rs, "student_id"),
            rs.getString("content"),
            rs.getString("repo_url"),
            rs.getTimestamp("submitted_at").toLocalDateTime(),
            rs.getBigDecimal("raw_points"),
            rs.getString("feedback"));

    private final JdbcTemplate jdbcTemplate;

    public JdbcSubmissionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static FixedDeadline toDeadline(LocalDate deadline) {
        return deadline == null ? null : new FixedDeadline(deadline);
    }

    @Override
    public Optional<Submission> findById(long id) {
        return jdbcTemplate.query(SELECT + "WHERE s.id = ?", MAPPER, id).stream().findFirst();
    }

    @Override
    public List<Submission> findAll() {
        return jdbcTemplate.query(SELECT + "ORDER BY st.full_name, e.deadline", MAPPER);
    }

    @Override
    public List<Submission> findByStudent(long studentId) {
        return jdbcTemplate.query(SELECT + "WHERE s.student_id = ?", MAPPER, studentId);
    }

    @Override
    public boolean exists(long exerciseId, long studentId) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM submission WHERE exercise_id = ? AND student_id = ?",
                Integer.class, exerciseId, studentId) > 0;
    }

    @Override
    public long create(long exerciseId, long studentId, String content, String repoUrl, LocalDateTime submittedAt) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO submission (exercise_id, student_id, content, repo_url, submitted_at) "
                        + "VALUES (?, ?, ?, ?, ?) RETURNING id",
                Long.class, exerciseId, studentId, content, repoUrl, Timestamp.valueOf(submittedAt));
    }

    @Override
    public void saveGrade(Submission graded) {
        jdbcTemplate.update("UPDATE submission SET raw_points = ?, feedback = ?, graded_at = now() WHERE id = ?",
                graded.rawPoints(), graded.feedback(), graded.id());
    }
}
