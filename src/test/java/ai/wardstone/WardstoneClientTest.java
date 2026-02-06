package ai.wardstone;

import ai.wardstone.exception.*;
import ai.wardstone.model.DetectRequest;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class WardstoneClientTest {

    private static final String VALID_KEY = "wst_test_key_12345678";

    // -----------------------------------------------------------------------
    // Constructor: API key validation
    // -----------------------------------------------------------------------

    @Test
    void constructorRequiresApiKey() {
        // Ensure env var is not set for this test
        String envKey = System.getenv("WARDSTONE_API_KEY");
        if (envKey != null && !envKey.isEmpty()) {
            // Skip: env var is set, cannot test missing key scenario
            return;
        }
        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder().build()
                ));
        assertTrue(ex.getMessage().contains("API key is required"));
    }

    @Test
    void constructorRejectsEmptyApiKey() {
        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder().apiKey("").build()
                ));
        assertTrue(ex.getMessage().contains("API key is required"));
    }

    @Test
    void constructorRejectsWhitespaceApiKey() {
        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder().apiKey("   ").build()
                ));
        assertTrue(ex.getMessage().contains("API key is required"));
    }

    @Test
    void constructorRejectsShortApiKey() {
        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> new WardstoneClient("short"));
        assertTrue(ex.getMessage().contains("too short"));
    }

    @Test
    void constructorTrimsApiKey() {
        WardstoneClient client = new WardstoneClient("  " + VALID_KEY + "  ");
        assertNotNull(client);
    }

    @Test
    void constructorAcceptsValidApiKey() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        assertNotNull(client);
    }

    // -----------------------------------------------------------------------
    // Constructor: base URL validation
    // -----------------------------------------------------------------------

    @Test
    void constructorRejectsInvalidBaseUrl() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("not-a-url")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("Invalid baseUrl"));
    }

    @Test
    void constructorRejectsFtpBaseUrl() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("ftp://example.com")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("protocol"));
    }

    @Test
    void constructorRejectsHttpForNonLocalhost() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("http://example.com")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("HTTP is only allowed for loopback"));
    }

    @Test
    void constructorRejectsHttpForLocalhostHostname() {
        // Hostname "localhost" is rejected to prevent DNS rebinding; use 127.0.0.1 instead
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("http://localhost:3000")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("HTTP is only allowed for loopback"));
    }

    @Test
    void constructorAllowsHttpFor127001() {
        WardstoneClient client = new WardstoneClient(
                WardstoneClientOptions.builder()
                        .apiKey(VALID_KEY)
                        .baseUrl("http://127.0.0.1:3000")
                        .build()
        );
        assertNotNull(client);
    }

    @Test
    void constructorRejectsCredentialsInUrl() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("https://user:pass@example.com")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("credentials"));
    }

    @Test
    void constructorRejectsQueryStringInUrl() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("https://example.com?foo=bar")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("query"));
    }

    @Test
    void constructorRejectsFragmentInUrl() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .baseUrl("https://example.com#frag")
                                .build()
                ));
        assertTrue(ex.getMessage().contains("fragment"));
    }

    // -----------------------------------------------------------------------
    // Constructor: timeout validation
    // -----------------------------------------------------------------------

    @Test
    void constructorRejectsZeroTimeout() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .timeout(Duration.ZERO)
                                .build()
                ));
        assertTrue(ex.getMessage().contains("timeout"));
    }

    @Test
    void constructorRejectsNegativeTimeout() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .timeout(Duration.ofMillis(-1))
                                .build()
                ));
        assertTrue(ex.getMessage().contains("timeout"));
    }

    // -----------------------------------------------------------------------
    // Constructor: maxRetries validation
    // -----------------------------------------------------------------------

    @Test
    void constructorRejectsNegativeMaxRetries() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .maxRetries(-1)
                                .build()
                ));
        assertTrue(ex.getMessage().contains("maxRetries"));
    }

    @Test
    void constructorRejectsExcessiveMaxRetries() {
        WardstoneException ex = assertThrows(WardstoneException.class,
                () -> new WardstoneClient(
                        WardstoneClientOptions.builder()
                                .apiKey(VALID_KEY)
                                .maxRetries(11)
                                .build()
                ));
        assertTrue(ex.getMessage().contains("maxRetries"));
    }

    @Test
    void constructorAcceptsZeroMaxRetries() {
        WardstoneClient client = new WardstoneClient(
                WardstoneClientOptions.builder()
                        .apiKey(VALID_KEY)
                        .maxRetries(0)
                        .build()
        );
        assertNotNull(client);
    }

    // -----------------------------------------------------------------------
    // Input validation: detect method
    // -----------------------------------------------------------------------

    @Test
    void detectRejectsNullText() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> client.detect((String) null));
        assertTrue(ex.getMessage().contains("non-empty string"));
    }

    @Test
    void detectRejectsEmptyText() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> client.detect(""));
        assertTrue(ex.getMessage().contains("non-empty string"));
    }

    @Test
    void detectRejectsTooLongText() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        // Build a string that exceeds the max length
        char[] chars = new char[8_000_001];
        java.util.Arrays.fill(chars, 'a');
        String longText = new String(chars);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> client.detect(longText));
        assertTrue(ex.getMessage().contains("exceeds maximum length"));
    }

    @Test
    void detectTooLongTextHasMaxLength() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        char[] chars = new char[8_000_001];
        java.util.Arrays.fill(chars, 'a');
        String longText = new String(chars);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> client.detect(longText));
        assertEquals(8_000_000, ex.getMaxLength());
    }

    @Test
    void detectRejectsInvalidScanStrategy() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        DetectRequest request = new DetectRequest("hello").scanStrategy("invalid");

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> client.detect(request));
        assertTrue(ex.getMessage().contains("scan_strategy"));
    }

    @Test
    void detectAcceptsStringInput() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        try {
            client.detect("Hello world");
            fail("Expected connection error (no server)");
        } catch (BadRequestException e) {
            fail("String input should be accepted: " + e.getMessage());
        } catch (Exception e) {
            // Expected: connection error because no server is running
            assertTrue(true);
        }
    }

    @Test
    void detectAcceptsDetectRequestInput() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        try {
            client.detect(new DetectRequest("Hello world"));
            fail("Expected connection error (no server)");
        } catch (BadRequestException e) {
            fail("DetectRequest input should be accepted: " + e.getMessage());
        } catch (Exception e) {
            // Expected: connection error because no server is running
            assertTrue(true);
        }
    }

    // -----------------------------------------------------------------------
    // Security: toString excludes API key
    // -----------------------------------------------------------------------

    @Test
    void toStringExcludesApiKey() {
        WardstoneClient client = new WardstoneClient("wst_secret_key_12345678");
        String str = client.toString();

        assertFalse(str.contains("wst_secret_key_12345678"),
                "toString() must not contain the API key");
        assertTrue(str.contains("wardstone-java"),
                "toString() should identify the SDK");
    }

    // -----------------------------------------------------------------------
    // Exception hierarchy
    // -----------------------------------------------------------------------

    @Test
    void authenticationExceptionHasCorrectFields() {
        AuthenticationException ex = new AuthenticationException("test");
        assertEquals(401, ex.getStatus());
        assertEquals("authentication_error", ex.getCode());
        assertEquals("test", ex.getMessage());
    }

    @Test
    void badRequestExceptionHasMaxLength() {
        BadRequestException ex = new BadRequestException("too long", "text_too_long", 8000000);
        assertEquals(400, ex.getStatus());
        assertEquals("text_too_long", ex.getCode());
        assertEquals(8000000, ex.getMaxLength());
    }

    @Test
    void rateLimitExceptionHasRetryAfter() {
        RateLimitException ex = new RateLimitException("slow down", 30);
        assertEquals(429, ex.getStatus());
        assertEquals("rate_limit_error", ex.getCode());
        assertEquals(30, ex.getRetryAfter());
    }

    @Test
    void connectionExceptionHasNoStatus() {
        ConnectionException ex = new ConnectionException("failed");
        assertNull(ex.getStatus());
        assertEquals("connection_error", ex.getCode());
    }

    @Test
    void timeoutExceptionHasNoStatus() {
        TimeoutException ex = new TimeoutException("timed out");
        assertNull(ex.getStatus());
        assertEquals("timeout_error", ex.getCode());
    }

    @Test
    void allExceptionsExtendWardstoneException() {
        assertTrue(WardstoneException.class.isAssignableFrom(AuthenticationException.class));
        assertTrue(WardstoneException.class.isAssignableFrom(BadRequestException.class));
        assertTrue(WardstoneException.class.isAssignableFrom(PermissionException.class));
        assertTrue(WardstoneException.class.isAssignableFrom(RateLimitException.class));
        assertTrue(WardstoneException.class.isAssignableFrom(InternalServerException.class));
        assertTrue(WardstoneException.class.isAssignableFrom(ConnectionException.class));
        assertTrue(WardstoneException.class.isAssignableFrom(TimeoutException.class));
    }

    @Test
    void allExceptionsAreUnchecked() {
        assertTrue(RuntimeException.class.isAssignableFrom(WardstoneException.class));
    }

    // -----------------------------------------------------------------------
    // Security: serialization prevention
    // -----------------------------------------------------------------------

    @Test
    void serializationIsBlocked() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        assertThrows(java.io.NotSerializableException.class, () -> {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            java.io.ObjectOutputStream oos = new java.io.ObjectOutputStream(baos);
            oos.writeObject(client);
        });
    }

    // -----------------------------------------------------------------------
    // Security: clone prevention
    // -----------------------------------------------------------------------

    @Test
    void cloneIsBlocked() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        java.lang.reflect.Method cloneMethod;
        try {
            cloneMethod = WardstoneClient.class.getDeclaredMethod("clone");
            cloneMethod.setAccessible(true);
            assertThrows(CloneNotSupportedException.class, () -> {
                try {
                    cloneMethod.invoke(client);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            });
        } catch (NoSuchMethodException e) {
            fail("clone() method should be overridden");
        }
    }

    // -----------------------------------------------------------------------
    // Security: WardstoneClientOptions toString excludes API key
    // -----------------------------------------------------------------------

    @Test
    void optionsToStringExcludesApiKey() {
        WardstoneClientOptions options = WardstoneClientOptions.builder()
                .apiKey("wst_secret_key_12345678")
                .baseUrl("https://wardstone.ai")
                .build();
        String str = options.toString();
        assertFalse(str.contains("wst_secret_key_12345678"),
                "WardstoneClientOptions.toString() must not contain the API key");
    }

    // -----------------------------------------------------------------------
    // Security: WardstoneClientOptions getApiKey is package-private
    // -----------------------------------------------------------------------

    @Test
    void optionsGetApiKeyIsNotPublic() throws NoSuchMethodException {
        java.lang.reflect.Method method = WardstoneClientOptions.class.getDeclaredMethod("getApiKey");
        assertFalse(java.lang.reflect.Modifier.isPublic(method.getModifiers()),
                "getApiKey() should not be public");
    }

    // -----------------------------------------------------------------------
    // Security: detect rejects null DetectRequest
    // -----------------------------------------------------------------------

    @Test
    void detectRejectsNullRequest() {
        WardstoneClient client = new WardstoneClient(VALID_KEY);
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> client.detect((DetectRequest) null));
        assertTrue(ex.getMessage().contains("must not be null"));
    }

    // -----------------------------------------------------------------------
    // JSON parser: nesting depth limit
    // -----------------------------------------------------------------------

    @Test
    void jsonParserRejectsDeepNesting() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) sb.append("{\"a\":");
        sb.append("1");
        for (int i = 0; i < 200; i++) sb.append("}");

        assertThrows(IllegalArgumentException.class,
                () -> ai.wardstone.internal.Json.parse(sb.toString()));
    }

    // -----------------------------------------------------------------------
    // JSON parser: number length limit
    // -----------------------------------------------------------------------

    @Test
    void jsonParserRejectsVeryLongNumbers() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) sb.append('1');

        assertThrows(IllegalArgumentException.class,
                () -> ai.wardstone.internal.Json.parse(sb.toString()));
    }

    // -----------------------------------------------------------------------
    // Security: WardstoneClientOptions serialization prevention
    // -----------------------------------------------------------------------

    @Test
    void optionsSerializationIsBlocked() {
        WardstoneClientOptions options = WardstoneClientOptions.builder()
                .apiKey(VALID_KEY).build();
        assertThrows(java.io.NotSerializableException.class, () -> {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            java.io.ObjectOutputStream oos = new java.io.ObjectOutputStream(baos);
            oos.writeObject(options);
        });
    }

    // -----------------------------------------------------------------------
    // Security: apiKey field is transient
    // -----------------------------------------------------------------------

    @Test
    void clientApiKeyFieldIsTransient() throws NoSuchFieldException {
        java.lang.reflect.Field field = WardstoneClient.class.getDeclaredField("apiKey");
        assertTrue(java.lang.reflect.Modifier.isTransient(field.getModifiers()),
                "apiKey field should be transient");
    }

    @Test
    void optionsApiKeyFieldIsTransient() throws NoSuchFieldException {
        java.lang.reflect.Field field = WardstoneClientOptions.class.getDeclaredField("apiKey");
        assertTrue(java.lang.reflect.Modifier.isTransient(field.getModifiers()),
                "apiKey field should be transient");
    }
}
