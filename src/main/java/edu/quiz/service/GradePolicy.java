package edu.quiz.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Shared grading scale used by student results and instructor reports. */
public final class GradePolicy {
    public static final String FAIL = "Fail";
    public static final String GOOD = "Good";
    public static final String VERY_GOOD = "Very Good";
    public static final String EXCELLENT = "Excellent";

    public record Evaluation(String category, String outcome, BigDecimal percentage) {}

    private GradePolicy() {}

    /** Scale: below 50 Fail; 50–74.99 Good; 75–84.99 Very Good; 85+ Excellent. */
    public static Evaluation evaluate(BigDecimal score, BigDecimal maximum) {
        if (score == null || maximum == null || maximum.signum() <= 0) return null;
        BigDecimal percentage = score.multiply(BigDecimal.valueOf(100))
                .divide(maximum, 4, RoundingMode.HALF_UP);
        if (percentage.compareTo(BigDecimal.valueOf(50)) < 0)
            return new Evaluation(FAIL, "Fail", percentage);
        if (percentage.compareTo(BigDecimal.valueOf(75)) < 0)
            return new Evaluation(GOOD, "Pass", percentage);
        if (percentage.compareTo(BigDecimal.valueOf(85)) < 0)
            return new Evaluation(VERY_GOOD, "Pass", percentage);
        return new Evaluation(EXCELLENT, "Pass", percentage);
    }
}
