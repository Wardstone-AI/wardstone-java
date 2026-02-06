package ai.wardstone.exception;

/**
 * Base exception for all Wardstone SDK errors.
 */
public class WardstoneException extends RuntimeException {

    private final Integer status;
    private final String code;

    public WardstoneException(String message) {
        this(message, null, null);
    }

    public WardstoneException(String message, Integer status, String code) {
        super(message);
        this.status = status;
        this.code = code;
    }

    /** HTTP status code, or {@code null} for non-HTTP errors. */
    public Integer getStatus() {
        return status;
    }

    /** Machine-readable error code, or {@code null} if unavailable. */
    public String getCode() {
        return code;
    }
}
