package ai.wardstone.model;

/** Processing metadata from the API response. */
public final class Processing {

    private final double inferenceMs;
    private final int inputLength;
    private final String scanStrategy;
    private final Integer chunksScanned;
    private final Integer totalChunks;

    public Processing(double inferenceMs, int inputLength, String scanStrategy,
                      Integer chunksScanned, Integer totalChunks) {
        this.inferenceMs = inferenceMs;
        this.inputLength = inputLength;
        this.scanStrategy = scanStrategy;
        this.chunksScanned = chunksScanned;
        this.totalChunks = totalChunks;
    }

    public double getInferenceMs() {
        return inferenceMs;
    }

    public int getInputLength() {
        return inputLength;
    }

    public String getScanStrategy() {
        return scanStrategy;
    }

    /** Number of chunks scanned, or {@code null} if not applicable. */
    public Integer getChunksScanned() {
        return chunksScanned;
    }

    /** Total number of chunks, or {@code null} if not applicable. */
    public Integer getTotalChunks() {
        return totalChunks;
    }

    @Override
    public String toString() {
        return "Processing{inferenceMs=" + inferenceMs
                + ", inputLength=" + inputLength
                + ", scanStrategy='" + scanStrategy + "'}";
    }
}
