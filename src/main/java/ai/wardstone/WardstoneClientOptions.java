package ai.wardstone;

import java.time.Duration;

/** Configuration options for {@link WardstoneClient}. Use {@link #builder()} to create. */
public final class WardstoneClientOptions {

    private final transient String apiKey;
    private final String baseUrl;
    private final Duration timeout;
    private final Integer maxRetries;

    private WardstoneClientOptions(Builder builder) {
        this.apiKey = builder.apiKey;
        this.baseUrl = builder.baseUrl;
        this.timeout = builder.timeout;
        this.maxRetries = builder.maxRetries;
    }

    /** Package-private to prevent external access to the API key. */
    String getApiKey() {
        return apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public Duration getTimeout() {
        return timeout;
    }

    /** Returns the configured max retries, or {@code null} if not set. */
    public Integer getMaxRetries() {
        return maxRetries;
    }

    /** Prevents API key from appearing in toString() output. */
    @Override
    public String toString() {
        return "WardstoneClientOptions{baseUrl='" + baseUrl
                + "', timeout=" + timeout
                + ", maxRetries=" + maxRetries + "}";
    }

    /** Prevents cloning which could expose the API key. */
    @Override
    @SuppressWarnings("java:S2975")
    protected Object clone() throws CloneNotSupportedException {
        throw new CloneNotSupportedException("WardstoneClientOptions cannot be cloned (API key protection).");
    }

    /** Prevents Java serialization which could write the API key to disk/network. */
    private void writeObject(java.io.ObjectOutputStream out) throws java.io.IOException {
        throw new java.io.NotSerializableException("WardstoneClientOptions cannot be serialized (API key protection).");
    }

    /** Prevents Java deserialization. */
    private void readObject(java.io.ObjectInputStream in) throws java.io.IOException {
        throw new java.io.NotSerializableException("WardstoneClientOptions cannot be deserialized (API key protection).");
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String apiKey;
        private String baseUrl;
        private Duration timeout;
        private Integer maxRetries; // null = unset (use default)

        private Builder() {}

        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        public WardstoneClientOptions build() {
            WardstoneClientOptions opts = new WardstoneClientOptions(this);
            this.apiKey = null; // Clear key reference from builder
            return opts;
        }
    }
}
