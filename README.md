# wardstone-java

Java SDK for the [Wardstone](https://wardstone.ai) LLM security API.

## Install

### Maven

```xml
<dependency>
    <groupId>ai.wardstone</groupId>
    <artifactId>wardstone-client</artifactId>
    <version>0.1.0</version>
</dependency>
```

### Gradle

```groovy
implementation 'ai.wardstone:wardstone-client:0.1.0'
```

## Usage

```java
import ai.wardstone.WardstoneClient;
import ai.wardstone.model.DetectResult;

WardstoneClient client = new WardstoneClient("YOUR_API_KEY");

// Scan text for threats
DetectResult result = client.detect(userInput);

if (result.isFlagged()) {
    System.out.println("Threat detected: " + result.getPrimaryCategory());
    System.out.println("Prompt attack risk: " + result.getRiskBands().getPromptAttack().getLevel());
    System.out.println("Content violation risk: " + result.getRiskBands().getContentViolation().getLevel());
    System.out.println("Data leakage risk: " + result.getRiskBands().getDataLeakage().getLevel());
}
```

## Configuration

```java
import ai.wardstone.WardstoneClient;
import ai.wardstone.WardstoneClientOptions;
import ai.wardstone.model.DetectRequest;

import java.time.Duration;

// Full configuration via builder
WardstoneClient client = new WardstoneClient(
    WardstoneClientOptions.builder()
        .apiKey("wrd_live_...")
        .baseUrl("https://wardstone.ai")
        .timeout(Duration.ofSeconds(30))
        .maxRetries(2)
        .build()
);

// Or use WARDSTONE_API_KEY environment variable
WardstoneClient client = new WardstoneClient(
    WardstoneClientOptions.builder().build()
);

// Advanced request options
DetectResult result = client.detect(
    new DetectRequest("user input")
        .scanStrategy("full-scan")
        .includeRawScores(true)
);
```

## Error Handling

```java
import ai.wardstone.exception.*;

try {
    DetectResult result = client.detect(text);
} catch (AuthenticationException e) {
    // Invalid or missing API key (401)
} catch (RateLimitException e) {
    // Rate limit exceeded (429)
    System.out.println("Retry after: " + e.getRetryAfter() + "s");
} catch (BadRequestException e) {
    // Invalid input (400)
} catch (InternalServerException e) {
    // Server error (5xx), retries exhausted
} catch (TimeoutException e) {
    // Request timed out
} catch (ConnectionException e) {
    // Network error
} catch (WardstoneException e) {
    // Any other Wardstone error
}
```

## Requirements

- Java 11+
- Zero runtime dependencies (uses `java.net.http.HttpClient`)

## Docs

Full API documentation: [wardstone.ai/docs](https://wardstone.ai/docs)
