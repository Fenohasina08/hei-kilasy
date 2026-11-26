package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.math.MathContext;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Grade transcript of a student.
 */
@Component
public class GradeReport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final BigDecimal MAX_GRADE = new BigDecimal("20");
    private static final BigDecimal PENALTY_PER_DAY = new BigDecimal("0.10");
    private static final BigDecimal MAX_PENALTY = new BigDecimal("0.50");

    public static final Date NO_DEADLINE = Date.valueOf("9999-12-31");

    /**
     * Number of started calendar days after the deadline.
     */
    public int daysLate(LocalDate deadline, LocalDateTime submittedAt) {
        if (deadline == null || submittedAt == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate());
        if (days <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, days);
    }

    public boolean isLate(LocalDate deadline, LocalDateTime submittedAt) {
        return daysLate(deadline, submittedAt) > 0;
    }

    /**
     * Final grade out of 20, with the late penalty (10% per started day, capped at 50%).
     */
    public BigDecimal finalGrade(BigDecimal rawPoints, BigDecimal maxPoints, LocalDate deadline, LocalDateTime submittedAt) {
        if (rawPoints == null) {
            return null;
        }
        int days = daysLate(deadline, submittedAt);
        BigDecimal penalty = PENALTY_PER_DAY
                .multiply(BigDecimal.valueOf(days))
                .min(MAX_PENALTY);
        BigDecimal base = rawPoints.multiply(MAX_GRADE)
                .divide(maxPoints, MathContext.DECIMAL128);
        BigDecimal grade = base.multiply(BigDecimal.ONE.subtract(penalty));
        if (grade.signum() < 0) {
            grade = BigDecimal.ZERO;
        }
        return grade.setScale(1, RoundingMode.HALF_UP);
    }

    public Map<String, Object> build(long studentId) {
        List<Map<String, Object>> students = jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", studentId);
        if (students.isEmpty()) {
            return null;
        }
        Map<String, Object> student = students.get(0);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT e.title, e.deadline, e.max_points, s.id AS submission_id, s.submitted_at, s.raw_points, s.feedback "
                        + "FROM exercise e LEFT JOIN submission s ON s.exercise_id = e.id AND s.student_id = ? "
                        + "ORDER BY e.deadline",
                studentId);

        List<Map<String, Object>> timedRows = jdbcTemplate.queryForList(
                "SELECT e.title, e.duration_minutes, es.started_at FROM exercise e "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = e.id AND es.student_id = ? "
                        + "WHERE e.duration_minutes IS NOT NULL",
                studentId);
        Map<String, Map<String, Object>> timedByTitle = new LinkedHashMap<>();
        for (Map<String, Object> timedRow : timedRows) {
            timedByTitle.put((String) timedRow.get("title"), timedRow);
        }

        List<Map<String, Object>> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int graded = 0;
        for (Map<String, Object> row : rows) {
            Map<String, Object> line = new LinkedHashMap<>();
            if (row.get("deadline") == null) {
                row.put("deadline", NO_DEADLINE);
            }
            LocalDate deadline = ((Date) row.get("deadline")).toLocalDate();
            line.put("exercise", row.get("title"));
            line.put("deadline", deadline);
            if (NO_DEADLINE.toLocalDate().equals(deadline)) {
                line.put("deadline", null);
            }

            if (row.get("submission_id") == null) {
                if (deadline.isBefore(LocalDate.now())) {
                    line.put("status", "NON RENDU");
                } else {
                    line.put("status", "À RENDRE");
                }
                line.put("grade", null);
            } else {
                LocalDateTime submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();
                line.put("submittedAt", submittedAt);
                line.put("late", submittedAt.toLocalDate().isAfter(deadline));
                line.put("late", isLate(deadline, submittedAt));
                if (row.get("raw_points") == null) {
                    line.put("status", "EN ATTENTE DE CORRECTION");
                    line.put("grade", null);
                } else {
                    BigDecimal raw = (BigDecimal) row.get("raw_points");
                    BigDecimal max = (BigDecimal) row.get("max_points");
                    BigDecimal grade = raw.multiply(new BigDecimal("20")).divide(max, 1, RoundingMode.HALF_UP);
                    line.put("status", "CORRIGÉ");
                    line.put("grade", grade);
                    BigDecimal finalGradeValue = finalGrade(raw, max, deadline, submittedAt);
                    line.put("grade", finalGradeValue);
                    total = total.subtract(grade).add(finalGradeValue);
                    line.put("feedback", row.get("feedback"));
                    total = total.add(grade);
                    graded++;
                }
            }
            Map<String, Object> timed = timedByTitle.get(row.get("title"));
            if (timed != null) {
                line.put("durationMinutes", timed.get("duration_minutes"));
                if (timed.get("started_at") != null) {
                    LocalDateTime startedAt = ((Timestamp) timed.get("started_at")).toLocalDateTime();
                    LocalDateTime end = (LocalDateTime) line.get("submittedAt");
                    if (end == null) {
                        end = LocalDateTime.now();
                    }
                    long seconds = Math.max(0, Duration.between(startedAt, end).getSeconds());
                    line.put("timeUsedSeconds", seconds);
                    line.put("timeUsed", formatTimeUsed(seconds));
                }
            }
            lines.add(line);
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reference", student.get("reference"));
        report.put("student", student.get("full_name"));
        report.put("email", student.get("email"));
        report.put("cohort", student.get("cohort"));
        report.put("exercises", lines);
        report.put("average", graded == 0 ? null : total.divide(new BigDecimal(graded), 2, RoundingMode.HALF_UP));
        return report;
    }

    private String formatTimeUsed(long seconds) {
        long minutes = seconds / 60;
        long rest = seconds % 60;
        return minutes + " min " + rest + " s";
    }
}
