package ai.wardstone.model;

/** Container for subcategory details. */
public final class Subcategories {

    private final SubcategoryDetail contentViolation;
    private final SubcategoryDetail dataLeakage;

    public Subcategories(SubcategoryDetail contentViolation, SubcategoryDetail dataLeakage) {
        this.contentViolation = contentViolation;
        this.dataLeakage = dataLeakage;
    }

    public SubcategoryDetail getContentViolation() {
        return contentViolation;
    }

    public SubcategoryDetail getDataLeakage() {
        return dataLeakage;
    }

    @Override
    public String toString() {
        return "Subcategories{contentViolation=" + contentViolation
                + ", dataLeakage=" + dataLeakage + "}";
    }
}
