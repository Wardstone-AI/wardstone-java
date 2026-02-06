package ai.wardstone.exception;

/**
 * Thrown on HTTP 400 responses or client-side input validation failures.
 */
public final class BadRequestException extends WardstoneException {

    private final Integer maxLength;

    public BadRequestException(String message) {
        this(message, null, null);
    }

    public BadRequestException(String message, String code, Integer maxLength) {
        super(message, 400, code != null ? code : "bad_request");
        this.maxLength = maxLength;
    }

    /** Maximum allowed text length, present when code is {@code text_too_long}. */
    public Integer getMaxLength() {
        return maxLength;
    }
}
