package lhm.util;

/**
 * Small argument-validation helpers shared by all packages (fail fast, one place for the rules).
 * nonNegative() and positive() are the executable form of the OCL-10 invariants.
 */
public final class Require {

    private Require() { }

    public static <T> T notNull(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " must not be null");
        }
        return value;
    }

    public static String text(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    public static double nonNegative(double value, String field) {
        if (value < 0 || Double.isNaN(value)) {
            throw new IllegalArgumentException("OCL-10 invariant violated: " + field + " must be >= 0 but was " + value);
        }
        return value;
    }

    public static int positive(int value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException("OCL-10 invariant violated: " + field + " must be > 0 but was " + value);
        }
        return value;
    }
}
