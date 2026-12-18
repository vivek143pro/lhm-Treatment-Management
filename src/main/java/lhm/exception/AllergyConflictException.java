package lhm.exception;

/** Exception flow E1: a chosen treatment item conflicts with a recorded allergy. */
public class AllergyConflictException extends BusinessRuleException {
    public AllergyConflictException(String message) {
        super(message);
    }
}
