package ai.wardstone.exception;

/**
 * Thrown when the API rate limit is exceeded (HTTP 429).
 */
public final class RateLimitException extends WardstoneException {

    private final Integer retryAfter;

    public RateLimitException(String message) {
        this(message, null);
    }

    public RateLimitException(String message, Integer retryAfter) {
        super(message, 429, "rate_limit_error");
        this.retryAfter = retryAfter;
    }

    /** Suggested retry delay in seconds, or {@code null} if not provided. */
    public Integer getRetryAfter() {
        return retryAfter;
    }
}
