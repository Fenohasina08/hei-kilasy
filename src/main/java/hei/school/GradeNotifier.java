package hei.school;

import java.math.BigDecimal;

/**
 * Send a grade notification to a student.
 *
 * Implementations can use SMS, WhatsApp, push, etc. The grading code only
 * depends on this abstraction, so changing provider does not affect it.
 */
public interface GradeNotifier {

    void notifyGrade(String phone, String title, BigDecimal grade);
}
