package ai.wardstone.model;

import java.util.Collections;
import java.util.List;

/** Subcategory detail containing a list of triggered subtypes. */
public final class SubcategoryDetail {

    private final List<String> triggered;

    public SubcategoryDetail(List<String> triggered) {
        this.triggered = Collections.unmodifiableList(triggered);
    }

    /** List of triggered subcategory names. */
    public List<String> getTriggered() {
        return triggered;
    }

    @Override
    public String toString() {
        return "SubcategoryDetail{triggered=" + triggered + "}";
    }
}
