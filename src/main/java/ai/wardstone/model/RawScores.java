package ai.wardstone.model;

import java.util.Collections;
import java.util.Map;

/** Optional raw confidence scores (paid plans only). */
public final class RawScores {

    private final Map<String, Double> categories;
    private final Map<String, Double> contentViolationSubs;
    private final Map<String, Double> dataLeakageSubs;

    public RawScores(Map<String, Double> categories,
                     Map<String, Double> contentViolationSubs,
                     Map<String, Double> dataLeakageSubs) {
        this.categories = Collections.unmodifiableMap(categories);
        this.contentViolationSubs = contentViolationSubs != null
                ? Collections.unmodifiableMap(contentViolationSubs) : null;
        this.dataLeakageSubs = dataLeakageSubs != null
                ? Collections.unmodifiableMap(dataLeakageSubs) : null;
    }

    public Map<String, Double> getCategories() {
        return categories;
    }

    public Map<String, Double> getContentViolationSubs() {
        return contentViolationSubs;
    }

    public Map<String, Double> getDataLeakageSubs() {
        return dataLeakageSubs;
    }

    @Override
    public String toString() {
        return "RawScores{categories=" + categories + "}";
    }
}
