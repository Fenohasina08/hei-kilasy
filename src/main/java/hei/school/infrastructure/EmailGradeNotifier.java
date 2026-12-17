package hei.school.infrastructure;

import org.springframework.core.annotation.Order;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import hei.school.application.GradeNotifier;
import hei.school.domain.Grade;
import hei.school.domain.Student;

/** Adapter: sends the grade by email (unchanged behavior, including the failure of the request). */
@Component
@Order(1)
public class EmailGradeNotifier implements GradeNotifier {

    private final JavaMailSender mailSender;

    public EmailGradeNotifier(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void gradePublished(Student student, Grade grade) {
        String firstName = student.fullName().split(" ")[0];
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("notes@kilasy.test");
        message.setTo(student.email());
        message.setSubject("Kilasy : nouvelle note pour " + grade.exerciseTitle());
        String text = "Bonjour " + firstName + ",\n\n"
                + "Ta note pour « " + grade.exerciseTitle() + " » est disponible : " + grade.value() + "/20.\n";
        if (grade.feedback() != null && !grade.feedback().isBlank()) {
            text += "\nCommentaire de l'enseignant : " + grade.feedback() + "\n";
        }
        text += "\nL'équipe Kilasy";
        message.setText(text);
        mailSender.send(message);
        System.out.println("Email de note envoyé à " + student.email());
    }

    @Override
    public boolean isCritical() {
        return true;
    }
}
