package hei.school.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import hei.school.application.GradeNotifier;
import hei.school.domain.Grade;
import hei.school.domain.Student;

/** Adapter: simulated SMS, written in the logs until the provider is chosen. */
@Component
@Order(2)
public class SmsGradeNotifier implements GradeNotifier {

    private static final Logger log = LoggerFactory.getLogger(SmsGradeNotifier.class);

    @Override
    public void gradePublished(Student student, Grade grade) {
        log.info("[SMS] {} : Votre note pour « {} » est disponible : {}/20.",
                student.phone(), grade.exerciseTitle(), String.valueOf(grade.value()).replace('.', ','));
    }
}
