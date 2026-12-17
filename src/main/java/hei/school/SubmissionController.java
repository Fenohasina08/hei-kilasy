package hei.school;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import hei.school.application.ExerciseRepository;
import hei.school.application.GradingService;
import hei.school.application.StudentRepository;
import hei.school.application.SubmissionRepository;
import hei.school.domain.Submission;
import hei.school.domain.SubmissionWindow;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubmissionController {

    @Autowired
    private SubmissionRepository submissions;

    @Autowired
    private ExerciseRepository exerciseRepository;

    @Autowired
    private StudentRepository students;

    @Autowired
    private GradingService gradingService;

    @PostMapping("/exercises/{id}/submissions")
    public ResponseEntity<?> submit(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId est obligatoire"));
        }
        long studentId = ((Number) body.get("studentId")).longValue();
        String content = (String) body.get("content");
        String repoUrl = (String) body.get("repoUrl");
        if ((content == null || content.isBlank()) && (repoUrl == null || repoUrl.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Il faut du code ou un lien vers un dépôt GitHub"));
        }
        if (repoUrl != null && !repoUrl.isBlank() && !repoUrl.startsWith("https://github.com/")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le lien doit pointer vers GitHub"));
        }

        Optional<Exercise> exercise = exerciseRepository.findById(id);
        if (exercise.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        if (students.findById(studentId).isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Étudiant introuvable"));
        }
        if (submissions.exists(id, studentId)) {
            return ResponseEntity.status(409).body(Map.of("error", "Cet étudiant a déjà soumis cet exercice"));
        }

        LocalDateTime now = LocalDateTime.now();
        if (exercise.get().hasTimeLimit()) {
            Optional<LocalDateTime> startedAt = exerciseRepository.findStart(id, studentId);
            if (startedAt.isEmpty()) {
                return ResponseEntity.status(422).body(Map.of("error",
                        "Cet exercice est minuté : démarrez-le avec POST /exercises/" + id + "/start avant de soumettre"));
            }
            SubmissionWindow timeLimit = exercise.get().timeLimit(startedAt.get());
            if (timeLimit.isLate(now)) {
                return ResponseEntity.status(422).body(Map.of("error",
                        "Temps écoulé : l'exercice durait " + exercise.get().getDurationMinutes() + " minutes et a été démarré à "
                                + startedAt.get()));
            }
        }
        boolean late = exercise.get().isLate(now);

        long submissionId = submissions.create(id, studentId, content, repoUrl, now);

        Map<String, Object> result = new HashMap<>();
        result.put("id", submissionId);
        result.put("submittedAt", now);
        result.put("late", late);
        result.put("message", late ? "Soumission enregistrée, mais en retard" : "Soumission enregistrée");
        return ResponseEntity.status(201).body(result);
    }

    @GetMapping("/submissions/{id}")
    public ResponseEntity<?> get(@PathVariable long id) {
        Optional<Submission> found = submissions.findById(id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        }
        Submission submission = found.get();

        Map<String, Object> result = new HashMap<>();
        result.put("id", submission.id());
        result.put("exercise", submission.exerciseTitle());
        result.put("studentId", submission.student().id());
        result.put("content", submission.content());
        result.put("repoUrl", submission.repoUrl());
        result.put("submittedAt", submission.submittedAt());
        result.put("late", submission.isLate());
        if (submission.isGraded()) {
            result.put("rawPoints", submission.rawPoints().doubleValue());
            result.put("grade", submission.grade().doubleValue());
            result.put("feedback", submission.feedback());
        }
        return ResponseEntity.ok(result);
    }

    @PutMapping("/submissions/{id}/grade")
    public ResponseEntity<?> grade(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("points") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "points est obligatoire"));
        }
        double points = ((Number) body.get("points")).doubleValue();
        String feedback = (String) body.get("feedback");

        Optional<Submission> found = submissions.findById(id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        }
        Submission graded;
        try {
            graded = gradingService.grade(found.get(), BigDecimal.valueOf(points), feedback);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", id);
        result.put("rawPoints", points);
        result.put("maxPoints", graded.maxPoints().doubleValue());
        result.put("grade", graded.grade().doubleValue());
        result.put("late", graded.isLate());
        result.put("feedback", feedback);
        return ResponseEntity.ok(result);
    }
}
