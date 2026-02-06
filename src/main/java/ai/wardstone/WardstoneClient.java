package ai.wardstone;

import ai.wardstone.exception.*;
import ai.wardstone.internal.Json;
import ai.wardstone.model.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

/**
 * Client for the Wardstone LLM security API.
 *
 * <p>This client is thread-safe and designed to be created once and reused
 * across requests. It manages an internal HTTP connection pool. Creating
 * many short-lived instances is not recommended.</p>
 *
 * <pre>{@code
 * WardstoneClient client = new WardstoneClient("YOUR_API_KEY");
 * DetectResult result = client.detect(userInput);
 * }</pre>
 */
public final class WardstoneClient {

    // --- Constants (matching all other SDKs) ---
    static final String DEFAULT_BASE_URL = "https://wardstone.ai";
    static final long DEFAULT_TIMEOUT_MS = 30_000;
    static final int DEFAULT_MAX_RETRIES = 2;
    static final int MAX_MAX_RETRIES = 10;
    static final long MAX_RETRY_DELAY_MS = 60_000;
    static final long MAX_CUMULATIVE_RETRY_MS = 120_000; // 2 minutes total retry time
    static final int MAX_RESPONSE_BYTES = 10 * 1024 * 1024;  // 10 MB
    static final int MAX_ERROR_BODY_BYTES = 65_536;           // 64 KB
    static final int MAX_TEXT_LENGTH = 8_000_000;
    static final int MAX_ERROR_MSG_LENGTH = 1000;
    static final int MIN_API_KEY_LENGTH = 8;

    private static final List<String> VALID_SCAN_STRATEGIES = Collections.unmodifiableList(Arrays.asList(
            "early-exit", "full-scan", "smart-sample"
    ));

    static final long MAX_TIMEOUT_MS = 300_000; // 5 minutes

    // Only literal loopback IPs (URI.getHost() returns bracketed form for IPv6)
    private static final Set<String> LOOPBACK_LITERALS = new HashSet<>(Arrays.asList(
            "127.0.0.1", "[::1]"
    ));

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\x00-\\x1F\\x7F]");

    // Connection error patterns -> safe messages (pre-compiled for performance)
    private static final Object[][] CONNECTION_ERROR_MAP = {
            {Pattern.compile("(?i)redirect"), "Request was redirected. Automatic redirects are disabled for security."},
            {Pattern.compile("(?i)refused"), "Connection refused"},
            {Pattern.compile("(?i)reset"), "Connection reset by peer"},
            {Pattern.compile("(?i)dns|enotfound|name.?resolution"), "DNS lookup failed"},
            {Pattern.compile("(?i)timed?\\s*out"), "Connection timed out"},
            {Pattern.compile("(?i)certificate|cert"), "TLS certificate error"},
            {Pattern.compile("(?i)ssl|tls"), "TLS/SSL error"},
            {Pattern.compile("(?i)eof|closed"), "Connection closed unexpectedly"},
    };

    private final transient String apiKey;
    private final String baseUrl;
    private final Duration timeout;
    private final int maxRetries;
    private final HttpClient httpClient;

    /**
     * Create a client with the given API key and default settings.
     *
     * @param apiKey your Wardstone API key
     */
    public WardstoneClient(String apiKey) {
        this(WardstoneClientOptions.builder().apiKey(apiKey).build());
    }

    /**
     * Create a client with full configuration.
     *
     * @param options client configuration built via {@link WardstoneClientOptions#builder()}
     */
    public WardstoneClient(WardstoneClientOptions options) {
        // Resolve API key
        String raw = options.getApiKey();
        if (raw == null || raw.isEmpty()) {
            raw = System.getenv("WARDSTONE_API_KEY");
        }
        if (raw == null || raw.trim().isEmpty()) {
            throw new AuthenticationException(
                    "API key is required. Pass it via the apiKey option or set the WARDSTONE_API_KEY environment variable."
            );
        }
        String key = raw.trim();
        if (key.length() < MIN_API_KEY_LENGTH) {
            throw new AuthenticationException(
                    "API key is too short (minimum " + MIN_API_KEY_LENGTH + " characters). "
                            + "Check that you are using a valid Wardstone API key."
            );
        }
        this.apiKey = key;

        // Resolve base URL
        String url = options.getBaseUrl();
        if (url == null || url.isEmpty()) {
            url = DEFAULT_BASE_URL;
        }
        this.baseUrl = validateBaseUrl(url);

        // Resolve timeout
        Duration t = options.getTimeout();
        if (t == null) {
            t = Duration.ofMillis(DEFAULT_TIMEOUT_MS);
        }
        if (t.isNegative() || t.isZero()) {
            throw new WardstoneException("timeout must be a positive duration.");
        }
        if (t.toMillis() > MAX_TIMEOUT_MS) {
            throw new WardstoneException("timeout must not exceed " + MAX_TIMEOUT_MS + "ms (5 minutes).");
        }
        this.timeout = t;

        // Resolve max retries
        Integer mrOpt = options.getMaxRetries();
        int mr = mrOpt != null ? mrOpt : DEFAULT_MAX_RETRIES;
        if (mr < 0 || mr > MAX_MAX_RETRIES) {
            throw new WardstoneException(
                    "maxRetries must be an integer between 0 and " + MAX_MAX_RETRIES + "."
            );
        }
        this.maxRetries = mr;

        // Create HTTP client with redirects disabled and TLS 1.2+ enforced
        try {
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, null, null);
            SSLParameters sslParams = new SSLParameters();
            sslParams.setProtocols(new String[]{"TLSv1.2", "TLSv1.3"});

            this.httpClient = HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .connectTimeout(this.timeout)
                    .sslContext(sslContext)
                    .sslParameters(sslParams)
                    .build();
        } catch (Exception e) {
            throw new WardstoneException("Failed to initialize TLS. Ensure your Java runtime supports TLS 1.2+.");
        }
    }

    /**
     * Analyze text for security threats.
     *
     * @param text the text to analyze
     * @return detection result with risk bands, subcategories, and processing info
     */
    public DetectResult detect(String text) {
        return detect(new DetectRequest(text));
    }

    /**
     * Analyze text for security threats with full request options.
     *
     * @param request the detection request
     * @return detection result with risk bands, subcategories, and processing info
     */
    public DetectResult detect(DetectRequest request) {
        if (request == null) {
            throw new BadRequestException("request must not be null.", "invalid_input", null);
        }
        String text = request.getText();
        String scanStrategy = request.getScanStrategy();
        Boolean includeRawScores = request.getIncludeRawScores();

        if (text == null || text.isEmpty()) {
            throw new BadRequestException("text must be a non-empty string.", "invalid_input", null);
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new BadRequestException(
                    "text exceeds maximum length of " + MAX_TEXT_LENGTH + " characters.",
                    "text_too_long", MAX_TEXT_LENGTH
            );
        }
        if (scanStrategy != null && !VALID_SCAN_STRATEGIES.contains(scanStrategy)) {
            throw new BadRequestException(
                    "Invalid scan_strategy. Must be one of: " + String.join(", ", VALID_SCAN_STRATEGIES) + ".",
                    "invalid_input", null
            );
        }

        // Build request body from known properties only (prevent property injection)
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        if (scanStrategy != null) {
            body.put("scan_strategy", scanStrategy);
        }
        if (includeRawScores != null) {
            body.put("include_raw_scores", includeRawScores);
        }

        ResponseData resp = doRequest("/api/detect", body);
        Map<String, Object> data = validateDetectResponse(resp.body);
        RateLimitInfo rateLimit = parseRateLimit(resp.headers);

        return buildResult(data, rateLimit);
    }

    /** Prevents API key from appearing in toString() output. */
    @Override
    public String toString() {
        return "WardstoneClient{sdk='wardstone-java'"
                + ", baseUrl='" + baseUrl + "'"
                + ", timeout=" + timeout.toMillis() + "ms"
                + ", maxRetries=" + maxRetries + "}";
    }

    /** Prevents cloning which could expose the API key via a second reference. */
    @Override
    @SuppressWarnings("java:S2975")
    protected Object clone() throws CloneNotSupportedException {
        throw new CloneNotSupportedException("WardstoneClient cannot be cloned (API key protection).");
    }

    /** Prevents Java serialization which could write the API key to disk/network. */
    private void writeObject(java.io.ObjectOutputStream out) throws java.io.IOException {
        throw new java.io.NotSerializableException("WardstoneClient cannot be serialized (API key protection).");
    }

    /** Prevents Java deserialization. */
    private void readObject(java.io.ObjectInputStream in) throws java.io.IOException {
        throw new java.io.NotSerializableException("WardstoneClient cannot be deserialized (API key protection).");
    }

    // -------------------------------------------------------------------------
    // Internal: HTTP request with retry
    // -------------------------------------------------------------------------

    private static final class ResponseData {
        final Map<String, Object> body;
        final java.net.http.HttpHeaders headers;

        ResponseData(Map<String, Object> body, java.net.http.HttpHeaders headers) {
            this.body = body;
            this.headers = headers;
        }
    }

    @SuppressWarnings("unchecked")
    private ResponseData doRequest(String path, Map<String, Object> body) {
        String url = baseUrl + path;
        String jsonBody = Json.stringify(body);

        long cumulativeRetryMs = 0;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(timeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "wardstone-java/" + Version.VALUE)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<java.io.InputStream> response;
            try {
                response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
            } catch (java.net.http.HttpTimeoutException e) {
                throw new TimeoutException("Request timed out after " + timeout.toMillis() + "ms");
            } catch (IOException e) {
                String msg = e.getMessage() != null ? e.getMessage() : "";
                throw new ConnectionException(sanitizeConnectionError(msg));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ConnectionException("Request interrupted");
            }

            // Check for redirect status codes (3xx)
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                closeQuietly(response.body());
                throw new ConnectionException(
                        "Request was redirected. Automatic redirects are disabled for security."
                );
            }

            if (status >= 200 && status < 300) {
                // Validate Content-Type
                String contentType = response.headers().firstValue("Content-Type").orElse("");
                if (!contentType.toLowerCase(Locale.ROOT).contains("application/json")) {
                    closeQuietly(response.body());
                    String safeCt = contentType.length() > 200 ? contentType.substring(0, 200) + "..." : contentType;
                    throw new WardstoneException(
                            "Unexpected Content-Type: \"" + safeCt + "\". "
                                    + "Expected application/json. This may indicate a proxy, CDN, "
                                    + "or captive portal intercepting the request."
                    );
                }

                // Pre-check Content-Length before reading body (fast fail)
                OptionalLong contentLength = response.headers().firstValueAsLong("Content-Length");
                if (contentLength.isPresent() && contentLength.getAsLong() > MAX_RESPONSE_BYTES) {
                    closeQuietly(response.body());
                    throw new WardstoneException(
                            "Response body too large (Content-Length: " + contentLength.getAsLong()
                                    + " bytes). Maximum: " + MAX_RESPONSE_BYTES + " bytes."
                    );
                }

                // Read response body with streaming size limit
                byte[] responseBody = readBounded(response.body(), MAX_RESPONSE_BYTES);

                String text;
                try {
                    text = new String(responseBody, java.nio.charset.StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new WardstoneException("Invalid API response: unable to decode UTF-8.");
                }

                Object parsed;
                try {
                    parsed = Json.parse(text);
                } catch (Exception e) {
                    throw new WardstoneException("Invalid API response: expected JSON.");
                }

                if (!(parsed instanceof Map)) {
                    throw new WardstoneException("Invalid API response: expected a JSON object.");
                }

                return new ResponseData((Map<String, Object>) parsed, response.headers());
            }

            // Error response: pre-check Content-Length, then read with streaming size limit
            byte[] errorBody;
            OptionalLong errContentLength = response.headers().firstValueAsLong("Content-Length");
            if (errContentLength.isPresent() && errContentLength.getAsLong() > MAX_ERROR_BODY_BYTES) {
                closeQuietly(response.body());
                errorBody = new byte[0];
            } else {
                errorBody = readBounded(response.body(), MAX_ERROR_BODY_BYTES);
            }

            // Retryable: 429 and 5xx
            boolean retryable = status == 429 || status >= 500;
            if (retryable && attempt < maxRetries) {
                long delay = getRetryDelay(response, attempt);
                cumulativeRetryMs += delay;
                if (cumulativeRetryMs > MAX_CUMULATIVE_RETRY_MS) {
                    // Exceeded cumulative retry budget; give up now
                    throwForStatus(status, response.headers(), errorBody);
                }
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ConnectionException("Request interrupted during retry backoff");
                }
                continue;
            }

            // Non-retryable or exhausted retries
            throwForStatus(status, response.headers(), errorBody);
        }

        throw new WardstoneException("Unexpected retry exhaustion");
    }

    private static long getRetryDelay(HttpResponse<?> response, int attempt) {
        // Check Retry-After header (numeric seconds only)
        Optional<String> retryAfter = response.headers().firstValue("Retry-After");
        if (retryAfter.isPresent()) {
            try {
                double seconds = Double.parseDouble(retryAfter.get());
                if (seconds > 0 && Double.isFinite(seconds)) {
                    long delayMs = Math.max(1L, (long) (seconds * 1000));
                    return Math.min(delayMs, MAX_RETRY_DELAY_MS);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        // Exponential backoff with jitter: 500ms, 1s, 2s, ... (randomized 50-100%)
        long base = Math.min(500L * (1L << attempt), 8000L);
        return (long) (base * (0.5 + ThreadLocalRandom.current().nextDouble() * 0.5));
    }

    @SuppressWarnings("unchecked")
    private void throwForStatus(int status, java.net.http.HttpHeaders headers, byte[] body) {
        String rawMessage = "Request failed";
        String errorCode = null;
        Integer maxLength = null;

        try {
            String text = new String(body, java.nio.charset.StandardCharsets.UTF_8);
            Object parsed = Json.parse(text);
            if (parsed instanceof Map) {
                Map<String, Object> map = (Map<String, Object>) parsed;
                Object msg = map.get("message");
                if (msg instanceof String) {
                    rawMessage = (String) msg;
                }
                Object err = map.get("error");
                if (err instanceof String) {
                    errorCode = (String) err;
                }
                Object ml = map.get("maxLength");
                if (ml instanceof Number) {
                    maxLength = ((Number) ml).intValue();
                }
            }
        } catch (Exception ignored) {
        }

        String message = sanitizeMessage(rawMessage);

        switch (status) {
            case 400:
                throw new BadRequestException(message, errorCode, maxLength);
            case 401:
                throw new AuthenticationException(message);
            case 403:
                throw new PermissionException(message);
            case 429:
                Integer retryAfterSec = null;
                Optional<String> ra = headers.firstValue("Retry-After");
                if (ra.isPresent()) {
                    try {
                        double val = Double.parseDouble(ra.get());
                        if (Double.isFinite(val) && val > 0) {
                            retryAfterSec = Math.min((int) Math.ceil(val), 3600);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
                throw new RateLimitException(message, retryAfterSec);
            default:
                if (status >= 500) {
                    throw new InternalServerException(message);
                }
                throw new WardstoneException(message, status, errorCode);
        }
    }

    // -------------------------------------------------------------------------
    // Internal: validation
    // -------------------------------------------------------------------------

    private static String validateBaseUrl(String url) {
        String trimmed = url.replaceAll("/+$", "");
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (Exception e) {
            String safeUrl = url.length() > 200 ? url.substring(0, 200) + "..." : url;
            safeUrl = CONTROL_CHARS.matcher(safeUrl).replaceAll("");
            throw new WardstoneException("Invalid baseUrl: \"" + safeUrl + "\" is not a valid URL.");
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equals("https") && !scheme.equals("http"))) {
            throw new WardstoneException(
                    "Invalid baseUrl protocol \"" + scheme + "\". Only https: and http: are supported."
            );
        }

        if (uri.getUserInfo() != null) {
            throw new WardstoneException("baseUrl must not contain credentials (user:pass@host).");
        }

        if ("http".equals(scheme)) {
            String host = uri.getHost();
            // Only allow literal loopback IP addresses for HTTP (no hostname resolution to avoid DNS rebinding)
            if (host == null || !LOOPBACK_LITERALS.contains(host)) {
                throw new WardstoneException(
                        "Insecure baseUrl: HTTP is only allowed for loopback IP addresses "
                                + "(127.0.0.1, [::1]). Use HTTPS for remote hosts."
                );
            }
        }

        if (uri.getQuery() != null) {
            throw new WardstoneException("baseUrl must not contain query parameters.");
        }

        if (uri.getFragment() != null) {
            throw new WardstoneException("baseUrl must not contain fragments.");
        }

        return trimmed;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> validateDetectResponse(Map<String, Object> data) {
        // Validate flagged
        Object flagged = data.get("flagged");
        if (!(flagged instanceof Boolean)) {
            throw new WardstoneException("Invalid API response: missing or invalid 'flagged' field.");
        }

        // Validate risk_bands
        Object bandsObj = data.get("risk_bands");
        if (!(bandsObj instanceof Map)) {
            throw new WardstoneException("Invalid API response: missing or invalid 'risk_bands' field.");
        }
        Map<String, Object> bands = (Map<String, Object>) bandsObj;
        for (String key : new String[]{"content_violation", "prompt_attack", "data_leakage", "unknown_links"}) {
            Object band = bands.get(key);
            if (!(band instanceof Map)) {
                throw new WardstoneException("Invalid API response: missing risk_bands." + key + ".");
            }
            Object level = ((Map<String, Object>) band).get("level");
            if (!(level instanceof String)) {
                throw new WardstoneException("Invalid API response: missing risk_bands." + key + ".level.");
            }
        }

        // Validate subcategories
        Object subsObj = data.get("subcategories");
        if (!(subsObj instanceof Map)) {
            throw new WardstoneException("Invalid API response: missing or invalid 'subcategories' field.");
        }
        Map<String, Object> subs = (Map<String, Object>) subsObj;
        for (String key : new String[]{"content_violation", "data_leakage"}) {
            Object sub = subs.get(key);
            if (!(sub instanceof Map)) {
                throw new WardstoneException("Invalid API response: missing subcategories." + key + ".");
            }
            Object triggered = ((Map<String, Object>) sub).get("triggered");
            if (!(triggered instanceof List)) {
                throw new WardstoneException(
                        "Invalid API response: subcategories." + key + ".triggered must be an array."
                );
            }
            for (Object item : (List<Object>) triggered) {
                if (!(item instanceof String)) {
                    throw new WardstoneException(
                            "Invalid API response: subcategories." + key + ".triggered must contain only strings."
                    );
                }
            }
        }

        // Validate unknown_links
        Object linksObj = data.get("unknown_links");
        if (!(linksObj instanceof Map)) {
            throw new WardstoneException("Invalid API response: missing or invalid 'unknown_links' field.");
        }
        Map<String, Object> links = (Map<String, Object>) linksObj;
        if (!(links.get("flagged") instanceof Boolean)) {
            throw new WardstoneException("Invalid API response: missing unknown_links.flagged.");
        }

        // Validate processing
        Object procObj = data.get("processing");
        if (!(procObj instanceof Map)) {
            throw new WardstoneException("Invalid API response: missing or invalid 'processing' field.");
        }
        Map<String, Object> proc = (Map<String, Object>) procObj;
        if (!(proc.get("inference_ms") instanceof Number)) {
            throw new WardstoneException("Invalid API response: missing processing.inference_ms.");
        }

        return data;
    }

    @SuppressWarnings("unchecked")
    private static DetectResult buildResult(Map<String, Object> data, RateLimitInfo rateLimit) {
        boolean flagged = (Boolean) data.get("flagged");

        // Risk bands
        Map<String, Object> bandsMap = (Map<String, Object>) data.get("risk_bands");
        RiskBands riskBands = new RiskBands(
                new RiskBand((String) ((Map<String, Object>) bandsMap.get("content_violation")).get("level")),
                new RiskBand((String) ((Map<String, Object>) bandsMap.get("prompt_attack")).get("level")),
                new RiskBand((String) ((Map<String, Object>) bandsMap.get("data_leakage")).get("level")),
                new RiskBand((String) ((Map<String, Object>) bandsMap.get("unknown_links")).get("level"))
        );

        // Primary category
        Object primaryCat = data.get("primary_category");
        String primaryCategory = primaryCat instanceof String ? (String) primaryCat : null;

        // Subcategories
        Map<String, Object> subsMap = (Map<String, Object>) data.get("subcategories");
        Map<String, Object> cvSub = (Map<String, Object>) subsMap.get("content_violation");
        Map<String, Object> dlSub = (Map<String, Object>) subsMap.get("data_leakage");
        Subcategories subcategories = new Subcategories(
                new SubcategoryDetail(toStringList((List<Object>) cvSub.get("triggered"))),
                new SubcategoryDetail(toStringList((List<Object>) dlSub.get("triggered")))
        );

        // Unknown links
        Map<String, Object> linksMap = (Map<String, Object>) data.get("unknown_links");
        UnknownLinks unknownLinks = new UnknownLinks(
                (Boolean) linksMap.get("flagged"),
                toInt(linksMap.get("unknown_count")),
                toInt(linksMap.get("known_count")),
                toInt(linksMap.get("total_urls")),
                linksMap.get("unknown_domains") instanceof List
                        ? toStringList((List<Object>) linksMap.get("unknown_domains"))
                        : Collections.emptyList()
        );

        // Processing
        Map<String, Object> procMap = (Map<String, Object>) data.get("processing");
        Processing processing = new Processing(
                ((Number) procMap.get("inference_ms")).doubleValue(),
                toInt(procMap.get("input_length")),
                procMap.get("scan_strategy") instanceof String ? (String) procMap.get("scan_strategy") : "early-exit",
                procMap.get("chunks_scanned") instanceof Number ? ((Number) procMap.get("chunks_scanned")).intValue() : null,
                procMap.get("total_chunks") instanceof Number ? ((Number) procMap.get("total_chunks")).intValue() : null
        );

        // Raw scores (optional)
        RawScores rawScores = null;
        Object rawObj = data.get("raw_scores");
        if (rawObj instanceof Map) {
            Map<String, Object> rawMap = (Map<String, Object>) rawObj;
            Map<String, Double> cats = toDoubleMap(rawMap.get("categories"));
            Map<String, Object> rawSubs = rawMap.get("subcategories") instanceof Map
                    ? (Map<String, Object>) rawMap.get("subcategories") : Collections.emptyMap();
            rawScores = new RawScores(
                    cats,
                    rawSubs.get("content_violation") instanceof Map
                            ? toDoubleMap(rawSubs.get("content_violation")) : null,
                    rawSubs.get("data_leakage") instanceof Map
                            ? toDoubleMap(rawSubs.get("data_leakage")) : null
            );
        }

        return new DetectResult(flagged, riskBands, primaryCategory, subcategories,
                unknownLinks, processing, rawScores, rateLimit);
    }

    private static RateLimitInfo parseRateLimit(java.net.http.HttpHeaders headers) {
        return new RateLimitInfo(
                parseIntHeader(headers, "X-RateLimit-Limit"),
                parseIntHeader(headers, "X-RateLimit-Remaining"),
                parseIntHeader(headers, "X-RateLimit-Reset")
        );
    }

    private static int parseIntHeader(java.net.http.HttpHeaders headers, String name) {
        Optional<String> val = headers.firstValue(name);
        if (val.isPresent()) {
            try {
                return Integer.parseInt(val.get());
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    // -------------------------------------------------------------------------
    // Internal: streaming body reader
    // -------------------------------------------------------------------------

    /** Read an InputStream up to maxBytes, throwing if the limit is exceeded. */
    private static byte[] readBounded(java.io.InputStream in, int maxBytes) {
        try (in) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > maxBytes) {
                    throw new WardstoneException(
                            "Response body too large (>" + maxBytes + " bytes). Maximum: " + maxBytes + " bytes."
                    );
                }
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } catch (WardstoneException e) {
            throw e;
        } catch (IOException e) {
            throw new ConnectionException("Failed to read response body");
        }
    }

    private static void closeQuietly(java.io.InputStream in) {
        try {
            if (in != null) in.close();
        } catch (IOException ignored) {
        }
    }

    // -------------------------------------------------------------------------
    // Internal: sanitization helpers
    // -------------------------------------------------------------------------

    private static String sanitizeMessage(String msg) {
        String truncated = msg.length() > MAX_ERROR_MSG_LENGTH
                ? msg.substring(0, MAX_ERROR_MSG_LENGTH) + "..."
                : msg;
        return CONTROL_CHARS.matcher(truncated).replaceAll("");
    }

    private static String sanitizeConnectionError(String msg) {
        for (Object[] entry : CONNECTION_ERROR_MAP) {
            if (((Pattern) entry[0]).matcher(msg).find()) {
                return (String) entry[1];
            }
        }
        return "Connection failed";
    }

    // -------------------------------------------------------------------------
    // Internal: type conversion helpers
    // -------------------------------------------------------------------------

    private static List<String> toStringList(List<Object> list) {
        List<String> result = new ArrayList<>(list.size());
        for (Object item : list) {
            result.add(item instanceof String ? (String) item : String.valueOf(item));
        }
        return result;
    }

    private static int toInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        return 0;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Double> toDoubleMap(Object value) {
        if (!(value instanceof Map)) return Collections.emptyMap();
        Map<String, Object> map = (Map<String, Object>) value;
        Map<String, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getValue() instanceof Number) {
                result.put(entry.getKey(), ((Number) entry.getValue()).doubleValue());
            }
        }
        return result;
    }
}
