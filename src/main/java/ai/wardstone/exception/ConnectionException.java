package ai.wardstone.exception;

/**
 * Thrown when a network connection failure occurs.
 */
public final class ConnectionException extends WardstoneException {

    public ConnectionException(String message) {
        super(message, null, "connection_error");
    }
}
