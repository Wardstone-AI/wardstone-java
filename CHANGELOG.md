# Changelog

## 0.1.0

- Initial release
- `WardstoneClient.detect()` for text threat detection
- Full security hardening (API key protection, TLS, redirect blocking, response size limits)
- Retry logic with exponential backoff and jitter
- Zero runtime dependencies (uses `java.net.http.HttpClient`)
