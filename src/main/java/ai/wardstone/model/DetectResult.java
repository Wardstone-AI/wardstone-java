package ai.wardstone.model;

/** Full detection result returned by {@code WardstoneClient.detect()}. */
public final class DetectResult {

    private final boolean flagged;
    private final RiskBands riskBands;
    private final String primaryCategory;
    private final Subcategories subcategories;
    private final UnknownLinks unknownLinks;
    private final Processing processing;
    private final RawScores rawScores;
    private final RateLimitInfo rateLimit;

    public DetectResult(boolean flagged, RiskBands riskBands, String primaryCategory,
                        Subcategories subcategories, UnknownLinks unknownLinks,
                        Processing processing, RawScores rawScores,
                        RateLimitInfo rateLimit) {
        this.flagged = flagged;
        this.riskBands = riskBands;
        this.primaryCategory = primaryCategory;
        this.subcategories = subcategories;
        this.unknownLinks = unknownLinks;
        this.processing = processing;
        this.rawScores = rawScores;
        this.rateLimit = rateLimit;
    }

    public boolean isFlagged() {
        return flagged;
    }

    public RiskBands getRiskBands() {
        return riskBands;
    }

    /** Primary threat category, or {@code null} if not flagged. */
    public String getPrimaryCategory() {
        return primaryCategory;
    }

    public Subcategories getSubcategories() {
        return subcategories;
    }

    public UnknownLinks getUnknownLinks() {
        return unknownLinks;
    }

    public Processing getProcessing() {
        return processing;
    }

    /** Raw confidence scores, or {@code null} if not requested or not available. */
    public RawScores getRawScores() {
        return rawScores;
    }

    public RateLimitInfo getRateLimit() {
        return rateLimit;
    }

    @Override
    public String toString() {
        return "DetectResult{flagged=" + flagged
                + ", primaryCategory='" + primaryCategory
                + "', riskBands=" + riskBands + "}";
    }
}
