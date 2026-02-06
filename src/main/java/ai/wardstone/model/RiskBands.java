package ai.wardstone.model;

/** Container for all four risk band categories. */
public final class RiskBands {

    private final RiskBand contentViolation;
    private final RiskBand promptAttack;
    private final RiskBand dataLeakage;
    private final RiskBand unknownLinks;

    public RiskBands(RiskBand contentViolation, RiskBand promptAttack,
                     RiskBand dataLeakage, RiskBand unknownLinks) {
        this.contentViolation = contentViolation;
        this.promptAttack = promptAttack;
        this.dataLeakage = dataLeakage;
        this.unknownLinks = unknownLinks;
    }

    public RiskBand getContentViolation() {
        return contentViolation;
    }

    public RiskBand getPromptAttack() {
        return promptAttack;
    }

    public RiskBand getDataLeakage() {
        return dataLeakage;
    }

    public RiskBand getUnknownLinks() {
        return unknownLinks;
    }

    @Override
    public String toString() {
        return "RiskBands{contentViolation=" + contentViolation
                + ", promptAttack=" + promptAttack
                + ", dataLeakage=" + dataLeakage
                + ", unknownLinks=" + unknownLinks + "}";
    }
}
