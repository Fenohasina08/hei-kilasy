package hei.school;

import java.sql.Timestamp;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import hei.school.application.ExportedSubmissions;
import hei.school.domain.Student;
import hei.school.domain.Submission;

/**
 * Grades export for the registrar's office (opened in Excel, semicolon separator).
 */
@RestController
public class GradeExport {

    @Autowired
    private ExportedSubmissions submissions;

    @GetMapping("/exports/grades.csv")
    public ResponseEntity<String> export() {
        StringBuilder csv = new StringBuilder();
        csv.append("reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n");
        for (Submission submission : submissions.findAll()) {
            Student student = submission.student();
            csv.append(student.reference()).append(';')
                    .append(student.fullName()).append(';')
                    .append(student.email()).append(';')
                    .append(student.cohort()).append(';')
                    .append(submission.exerciseTitle()).append(';')
                    .append(submission.deadline() == null ? "" : submission.deadline().deadline()).append(';')
                    .append(Timestamp.valueOf(submission.submittedAt())).append(';')
                    .append(submission.isLate() ? "oui" : "non").append(';')
                    .append(submission.isGraded() ? submission.grade().toPlainString().replace('.', ',') : "")
                    .append('\n');
        }

        return ResponseEntity.ok()
                .header("Content-Type", "text/csv; charset=UTF-8")
                .header("Content-Disposition", "attachment; filename=\"notes-kilasy.csv\"")
                .body(csv.toString());
    }
}
