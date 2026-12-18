package lhm.exception;

/** Thrown when an id passed to the system class does not match any known object. */
public class EntityNotFoundException extends RuntimeException {
    public EntityNotFoundException(String message) {
        super(message);
    }
}
