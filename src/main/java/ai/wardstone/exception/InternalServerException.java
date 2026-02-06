package ai.wardstone.exception;

/**
 * Thrown on HTTP 5xx server errors.
 */
public final class InternalServerException extends WardstoneException {

    public InternalServerException(String message) {
        super(message, 500, "internal_server_error");
    }
}
