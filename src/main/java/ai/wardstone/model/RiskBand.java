package ai.wardstone.model;

/** A single risk band with a level string. */
public final class RiskBand {

    private final String level;

    public RiskBand(String level) {
        this.level = level;
    }

    /** Risk level (e.g. "Low Risk", "Some Risk", "High Risk", "Severe Risk"). */
    public String getLevel() {
        return level;
    }

    @Override
    public String toString() {
        return "RiskBand{level='" + level + "'}";
    }
}
