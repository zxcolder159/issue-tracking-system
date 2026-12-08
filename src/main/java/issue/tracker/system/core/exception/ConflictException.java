package issue.tracker.system.core.exception;

public class ConflictException extends DomainException {

    public ConflictException(String message) {
        super(message);
    }
}
