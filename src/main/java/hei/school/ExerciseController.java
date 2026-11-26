package hei.school;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExerciseController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/exercises")
    public List<Exercise> list() {
        return jdbcTemplate.query("SELECT * FROM exercise ORDER BY deadline", (rs, i) -> {
            Exercise e = new Exercise();
            e.setId(rs.getLong("id"));
            e.setTeacherId(rs.getLong("teacher_id"));
            e.setTitle(rs.getString("title"));
            e.setDescription(rs.getString("description"));
            e.setMaxPoints(rs.getDouble("max_points"));
            e.setDurationMinutes((Integer) rs.getObject("duration_minutes"));
            if (rs.getDate("deadline") == null) {
                return e;
            }
            e.setDeadline(rs.getDate("deadline").toLocalDate());
            return e;
        });
    }

    @GetMapping("/exercises/{id}")
    public ResponseEntity<?> get(@PathVariable long id) {
        List<Exercise> found = jdbcTemplate.query("SELECT * FROM exercise WHERE id = ?", (rs, i) -> {
            Exercise e = new Exercise();
            e.setId(rs.getLong("id"));
            e.setTeacherId(rs.getLong("teacher_id"));
            e.setTitle(rs.getString("title"));
            e.setDescription(rs.getString("description"));
            e.setMaxPoints(rs.getDouble("max_points"));
            e.setDurationMinutes((Integer) rs.getObject("duration_minutes"));
            if (rs.getDate("deadline") == null) {
                return e;
            }
            e.setDeadline(rs.getDate("deadline").toLocalDate());
            return e;
        }, id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        return ResponseEntity.ok(found.get(0));
    }

    @PostMapping("/exercises/{id}/start")
    public ResponseEntity<?> start(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId est obligatoire"));
        }
        long studentId = ((Number) body.get("studentId")).longValue();

        List<Map<String, Object>> exercises = jdbcTemplate.queryForList("SELECT * FROM exercise WHERE id = ?", id);
        if (exercises.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        List<Map<String, Object>> students = jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", studentId);
        if (students.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Étudiant introuvable"));
        }
        Object durationValue = exercises.get(0).get("duration_minutes");
        if (durationValue == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cet exercice n'est pas chronométré"));
        }

        LocalDateTime startedAt = LocalDateTime.now();
        jdbcTemplate.update(
                "INSERT INTO exercise_start (exercise_id, student_id, started_at) VALUES (?, ?, ?) "
                        + "ON CONFLICT (exercise_id, student_id) DO UPDATE SET started_at = excluded.started_at",
                id, studentId, Timestamp.valueOf(startedAt));

        int durationMinutes = ((Number) durationValue).intValue();
        Map<String, Object> result = new HashMap<>();
        result.put("exerciseId", id);
        result.put("studentId", studentId);
        result.put("startedAt", startedAt);
        result.put("durationMinutes", durationMinutes);
        result.put("endsAt", startedAt.plusMinutes(durationMinutes));
        System.out.println("Chronomètre démarré : exercice " + id + ", étudiant " + studentId);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/exercises")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        String title = (String) body.get("title");
        if (title == null || title.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le titre est obligatoire"));
        }
        if (body.get("durationMinutes") != null && ((Number) body.get("durationMinutes")).intValue() <= 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "La durée doit être positive"));
        }
        if (body.get("deadline") == null && body.get("durationMinutes") != null) {
            body.put("deadline", "9999-12-31");
            body.put("_c3_timed_only", true);
        }
        if (body.get("deadline") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "L'échéance est obligatoire (format AAAA-MM-JJ)"));
        }
        LocalDate deadline;
        try {
            deadline = LocalDate.parse((String) body.get("deadline"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", "L'échéance est obligatoire (format AAAA-MM-JJ)"));
        }
        if (deadline.isBefore(LocalDate.now())) {
            return ResponseEntity.badRequest().body(Map.of("error", "L'échéance doit être dans le futur"));
        }
        double maxPoints = 20;
        if (body.get("maxPoints") != null) {
            maxPoints = ((Number) body.get("maxPoints")).doubleValue();
        }
        if (maxPoints <= 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le barème doit être positif"));
        }
        // TODO: get the logged-in teacher once authentication exists
        long teacherId = 1;
        if (body.get("teacherId") != null) {
            teacherId = ((Number) body.get("teacherId")).longValue();
        }

        jdbcTemplate.update(
                "INSERT INTO exercise (teacher_id, title, description, max_points, deadline) VALUES (?, ?, ?, ?, ?)",
                teacherId, title, body.get("description"), maxPoints, java.sql.Date.valueOf(deadline));
        Long id = jdbcTemplate.queryForObject("SELECT max(id) FROM exercise", Long.class);

        Integer durationMinutes = body.get("durationMinutes") == null
                ? null
                : ((Number) body.get("durationMinutes")).intValue();
        if (durationMinutes != null) {
            jdbcTemplate.update("UPDATE exercise SET duration_minutes = ? WHERE id = ?", durationMinutes, id);
        }
        if (Boolean.TRUE.equals(body.get("_c3_timed_only"))) {
            jdbcTemplate.update("UPDATE exercise SET deadline = NULL WHERE id = ?", id);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", id);
        result.put("title", title);
        result.put("maxPoints", maxPoints);
        result.put("deadline", deadline);
        if (durationMinutes != null) {
            result.put("durationMinutes", durationMinutes);
        }
        if (Boolean.TRUE.equals(body.get("_c3_timed_only"))) {
            result.put("deadline", null);
        }
        System.out.println("Nouvel exercice créé : " + title + " (id " + id + ")");
        return ResponseEntity.status(201).body(result);
    }
}
