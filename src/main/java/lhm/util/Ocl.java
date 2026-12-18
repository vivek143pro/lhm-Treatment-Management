package lhm.util;

import lhm.exception.BusinessRuleException;

/**
 * Executable form of the OCL constraints. Every check carries the ID of the OCL constraint it enforces
 * (OCL-01 ... OCL-13), so a failure message can be traced back to the business rules catalogue.
 */
public final class Ocl {
    private static final double TOLERANCE = 0.005;

    private Ocl() { }

    /** OCL pre: a violation means the caller broke the rule, so a BusinessRuleException is thrown. */
    public static void pre(String id, boolean condition, String message) {
        if (!condition) {
            throw new BusinessRuleException(id + " pre-condition failed: " + message);
        }
    }

    /** OCL post: a violation means the operation itself produced a wrong result. */
    public static void post(String id, boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(id + " post-condition failed: " + message);
        }
    }

    /** Money comparison that ignores floating-point noise. */
    public static boolean same(double a, double b) {
        return Math.abs(a - b) < TOLERANCE;
    }
}
