package ai.wardstone.model;

import java.util.Collections;
import java.util.List;

/** Unknown links detection data. */
public final class UnknownLinks {

    private final boolean flagged;
    private final int unknownCount;
    private final int knownCount;
    private final int totalUrls;
    private final List<String> unknownDomains;

    public UnknownLinks(boolean flagged, int unknownCount, int knownCount,
                        int totalUrls, List<String> unknownDomains) {
        this.flagged = flagged;
        this.unknownCount = unknownCount;
        this.knownCount = knownCount;
        this.totalUrls = totalUrls;
        this.unknownDomains = Collections.unmodifiableList(unknownDomains);
    }

    public boolean isFlagged() {
        return flagged;
    }

    public int getUnknownCount() {
        return unknownCount;
    }

    public int getKnownCount() {
        return knownCount;
    }

    public int getTotalUrls() {
        return totalUrls;
    }

    public List<String> getUnknownDomains() {
        return unknownDomains;
    }

    @Override
    public String toString() {
        return "UnknownLinks{flagged=" + flagged
                + ", unknownCount=" + unknownCount
                + ", knownCount=" + knownCount
                + ", totalUrls=" + totalUrls + "}";
    }
}
