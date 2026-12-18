package lhm.exception;

/** Thrown when an operation would break a business rule (BR1-BR4) or a lifecycle rule of a course. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
