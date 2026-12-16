package issue.tracker.system.error;

public class ConflictException extends DomainException {

    public ConflictException(String message) {
        super(message);
    }
}
