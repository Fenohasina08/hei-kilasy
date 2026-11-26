package hei.school;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Simulated SMS provider: writes the message to the application logs.
 */
@Component
public class SmsGradeNotifier implements GradeNotifier {

    @Value("${kilasy.sms.fail:false}")
    private boolean fail;

    @Override
    public void notifyGrade(String phone, String title, BigDecimal grade) {
        if (fail) {
            throw new IllegalStateException("Fournisseur SMS indisponible");
        }
        String note = grade.toPlainString().replace('.', ',');
        System.out.println("[SMS] " + phone + " : Votre note pour « " + title + " » est disponible : " + note + "/20.");
    }
}
