package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import hei.school.application.ExerciseRepository;
import hei.school.application.StudentRepository;
import hei.school.application.StudentSubmissions;
import hei.school.domain.Student;
import hei.school.domain.Submission;

/**
 * Grade transcript of a student.
 */
@Component
public class GradeReport {

    @Autowired
    private StudentRepository students;

    @Autowired
    private ExerciseRepository exercises;

    @Autowired
    private StudentSubmissions studentSubmissions;

    public Map<String, Object> build(long studentId) {
        Optional<Student> found = students.findById(studentId);
        if (found.isEmpty()) {
            return null;
        }
        Student student = found.get();

        Map<Long, Submission> submissionByExercise = new HashMap<>();
        for (Submission submission : studentSubmissions.findByStudent(studentId)) {
            submissionByExercise.put(submission.exerciseId(), submission);
        }

        List<Map<String, Object>> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int graded = 0;
        for (Exercise exercise : exercises.findAll()) {
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("exercise", exercise.getTitle());
            line.put("deadline", exercise.getDeadline());
            if (exercise.hasTimeLimit()) {
                line.put("durationMinutes", exercise.getDurationMinutes());
            }

            Submission submission = submissionByExercise.get(exercise.getId());
            if (submission == null) {
                if (exercise.getDeadline() != null && exercise.getDeadline().isBefore(LocalDate.now())) {
                    line.put("status", "NON RENDU");
                } else {
                    line.put("status", "À RENDRE");
                }
                line.put("grade", null);
            } else {
                line.put("submittedAt", submission.submittedAt());
                line.put("late", submission.isLate());
                if (exercise.hasTimeLimit()) {
                    exercises.findStart(exercise.getId(), studentId).ifPresent(startedAt -> line.put("timeUsedMinutes",
                            Duration.between(startedAt, submission.submittedAt()).toMinutes()));
                }
                if (!submission.isGraded()) {
                    line.put("status", "EN ATTENTE DE CORRECTION");
                    line.put("grade", null);
                } else {
                    BigDecimal grade = submission.grade();
                    line.put("status", "CORRIGÉ");
                    line.put("grade", grade);
                    line.put("feedback", submission.feedback());
                    total = total.add(grade);
                    graded++;
                }
            }
            lines.add(line);
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reference", student.reference());
        report.put("student", student.fullName());
        report.put("email", student.email());
        report.put("cohort", student.cohort());
        report.put("exercises", lines);
        report.put("average", graded == 0 ? null : total.divide(new BigDecimal(graded), 2, RoundingMode.HALF_UP));
        return report;
    }
}
