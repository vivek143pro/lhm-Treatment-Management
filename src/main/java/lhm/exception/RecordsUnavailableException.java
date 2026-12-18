package lhm.exception;

/** Exception flow E3: the Records System (legacy + document system) cannot be reached. */
public class RecordsUnavailableException extends RuntimeException {
    public RecordsUnavailableException(String message) {
        super(message);
    }
}
