package ai.wardstone.exception;

/**
 * Thrown when a request times out.
 */
public final class TimeoutException extends WardstoneException {

    public TimeoutException(String message) {
        super(message, null, "timeout_error");
    }
}
