package ai.wardstone.exception;

/**
 * Thrown when the API key lacks required permissions (HTTP 403).
 */
public final class PermissionException extends WardstoneException {

    public PermissionException(String message) {
        super(message, 403, "permission_error");
    }
}
