package hei.school.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Business rules for grading: the only place where a grade is computed.
 * Pure Java: no Spring, no SQL, so it can be tested alone.
 */
public final class GradeRules {

    private static final BigDecimal GRADE_SCALE = new BigDecimal("20");
    private static final BigDecimal PENALTY_PER_DAY = new BigDecimal("0.10");
    private static final BigDecimal MAX_PENALTY = new BigDecimal("0.50");

    private GradeRules() {
    }

    /** -10 % per started day of delay, capped at -50 %. */
    public static BigDecimal penaltyRate(long daysLate) {
        return PENALTY_PER_DAY.multiply(BigDecimal.valueOf(daysLate)).min(MAX_PENALTY);
    }

    /** Grade out of 20 after the late penalty, rounded once (half up) to one decimal. */
    public static BigDecimal penalizedGrade(BigDecimal rawPoints, BigDecimal maxPoints, long daysLate) {
        BigDecimal kept = BigDecimal.ONE.subtract(penaltyRate(daysLate));
        return rawPoints.multiply(GRADE_SCALE).multiply(kept).divide(maxPoints, 1, RoundingMode.HALF_UP);
    }
}
