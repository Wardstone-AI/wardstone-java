package ai.wardstone.exception;

/**
 * Thrown when the API key is missing or invalid (HTTP 401).
 */
public final class AuthenticationException extends WardstoneException {

    public AuthenticationException(String message) {
        super(message, 401, "authentication_error");
    }
}
