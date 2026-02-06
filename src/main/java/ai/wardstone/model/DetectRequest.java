package ai.wardstone.model;

/** Immutable request for the detect endpoint. */
public final class DetectRequest {

    private final String text;
    private final String scanStrategy;
    private final Boolean includeRawScores;

    public DetectRequest(String text) {
        this(text, null, null);
    }

    private DetectRequest(String text, String scanStrategy, Boolean includeRawScores) {
        this.text = text;
        this.scanStrategy = scanStrategy;
        this.includeRawScores = includeRawScores;
    }

    /** Return a new request with the given scan strategy ("early-exit", "full-scan", or "smart-sample"). */
    public DetectRequest scanStrategy(String strategy) {
        return new DetectRequest(this.text, strategy, this.includeRawScores);
    }

    /** Return a new request with the include_raw_scores flag set. */
    public DetectRequest includeRawScores(boolean include) {
        return new DetectRequest(this.text, this.scanStrategy, include);
    }

    public String getText() {
        return text;
    }

    public String getScanStrategy() {
        return scanStrategy;
    }

    public Boolean getIncludeRawScores() {
        return includeRawScores;
    }
}
