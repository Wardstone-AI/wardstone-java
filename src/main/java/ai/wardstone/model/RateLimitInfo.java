package ai.wardstone.model;

/** Rate limit information parsed from response headers. */
public final class RateLimitInfo {

    private final int limit;
    private final int remaining;
    private final int reset;

    public RateLimitInfo(int limit, int remaining, int reset) {
        this.limit = limit;
        this.remaining = remaining;
        this.reset = reset;
    }

    public int getLimit() {
        return limit;
    }

    public int getRemaining() {
        return remaining;
    }

    public int getReset() {
        return reset;
    }

    @Override
    public String toString() {
        return "RateLimitInfo{limit=" + limit
                + ", remaining=" + remaining
                + ", reset=" + reset + "}";
    }
}
