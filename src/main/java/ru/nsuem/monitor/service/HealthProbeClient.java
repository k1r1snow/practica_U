package ru.nsuem.monitor.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import ru.nsuem.monitor.model.FailureCategory;
import ru.nsuem.monitor.model.HealthCheckRecord;
import ru.nsuem.monitor.model.HealthStatus;
import ru.nsuem.monitor.model.MonitoredApp;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Executes HTTP health probes against Spring Boot Actuator Health endpoints
 * and classifies both Actuator-reported failures and network/HTTP/format errors.
 */
@Component
public class HealthProbeClient {

    private static final int MAX_RAW_DETAILS_LENGTH = 4000;
    private static final int MAX_ERROR_MESSAGE_LENGTH = 950;

    private final ObjectMapper objectMapper;

    public HealthProbeClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public HealthCheckRecord probe(MonitoredApp app) {
        Instant startedAt = Instant.now();
        long startNanos = System.nanoTime();

        HealthCheckRecord record = new HealthCheckRecord();
        record.setApp(app);
        record.setCheckedAt(startedAt);

        int timeoutMs = Math.max(app.getTimeoutMs(), 500);
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(timeoutMs))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(app.getHealthUrl()))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Accept", "application/json, application/vnd.spring-boot.actuator.v3+json, */*;q=0.8")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            record.setResponseTimeMs(elapsedMs);
            record.setHttpStatus(response.statusCode());

            analyzeResponse(record, response.statusCode(), response.body());
        } catch (HttpTimeoutException ex) {
            fillExceptionResult(record, startNanos, FailureCategory.TIMEOUT,
                    "Request timed out after " + timeoutMs + " ms: " + safeMessage(ex));
        } catch (IllegalArgumentException ex) {
            fillExceptionResult(record, startNanos, FailureCategory.CONNECTION_ERROR,
                    "Invalid health endpoint URI: " + safeMessage(ex));
        } catch (IOException ex) {
            fillExceptionResult(record, startNanos, FailureCategory.CONNECTION_ERROR,
                    "Connection failed (" + ex.getClass().getSimpleName() + "): " + safeMessage(ex));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            fillExceptionResult(record, startNanos, FailureCategory.UNKNOWN_ERROR,
                    "Health probe interrupted: " + safeMessage(ex));
        } catch (Exception ex) {
            fillExceptionResult(record, startNanos, FailureCategory.UNKNOWN_ERROR,
                    "Unexpected probe error (" + ex.getClass().getSimpleName() + "): " + safeMessage(ex));
        }

        return record;
    }

    /**
     * Parses HTTP response according to Spring Boot Actuator Health specification.
     * Note: Spring Boot Actuator commonly returns HTTP 503 with JSON {"status":"DOWN", ...}
     * when a service or one of its components is down.
     */
    void analyzeResponse(HealthCheckRecord record, int statusCode, String body) {
        String trimmedBody = body == null ? "" : body.trim();
        if (!trimmedBody.isEmpty()) {
            record.setRawDetails(truncate(trimmedBody, MAX_RAW_DETAILS_LENGTH));
        }

        JsonNode root = tryParseJson(trimmedBody);
        if (root != null && root.isObject() && root.has("status") && root.get("status").isTextual()) {
            String rawStatus = root.get("status").asText().trim().toUpperCase();
            HealthStatus parsedStatus = parseHealthStatus(rawStatus);
            record.setStatus(parsedStatus);

            if (parsedStatus == HealthStatus.UP && statusCode >= 200 && statusCode < 300) {
                record.setAvailable(true);
                record.setFailureCategory(FailureCategory.NONE);
                record.setErrorMessage(null);
                return;
            }

            // Service responded with valid Actuator payload indicating DOWN / OUT_OF_SERVICE / UNKNOWN
            record.setAvailable(false);
            record.setFailureCategory(FailureCategory.REPORTED_DOWN);
            String componentSummary = extractFailedComponents(root);
            String message = "Service reported status " + rawStatus + " (HTTP " + statusCode + ")";
            if (!componentSummary.isEmpty()) {
                message += "; failed components: " + componentSummary;
            }
            record.setErrorMessage(truncate(message, MAX_ERROR_MESSAGE_LENGTH));
            return;
        }

        // No valid Actuator Health JSON payload -> classify by HTTP status code or format error
        record.setStatus(HealthStatus.DOWN);
        record.setAvailable(false);

        if (statusCode >= 500) {
            record.setFailureCategory(FailureCategory.HTTP_5XX);
            record.setErrorMessage("Server returned HTTP " + statusCode + " without valid Actuator health JSON");
        } else if (statusCode >= 400) {
            record.setFailureCategory(FailureCategory.HTTP_4XX);
            record.setErrorMessage("Client/endpoint error HTTP " + statusCode + " on health endpoint");
        } else {
            record.setFailureCategory(FailureCategory.INVALID_RESPONSE);
            record.setErrorMessage("Invalid health payload (HTTP " + statusCode + "): missing JSON field 'status'");
        }
    }

    private void fillExceptionResult(
            HealthCheckRecord record, long startNanos, FailureCategory category, String message) {
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        record.setResponseTimeMs(elapsedMs);
        record.setStatus(HealthStatus.DOWN);
        record.setAvailable(false);
        record.setFailureCategory(category);
        record.setErrorMessage(truncate(message, MAX_ERROR_MESSAGE_LENGTH));
    }

    private JsonNode tryParseJson(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            return null;
        }
    }

    private HealthStatus parseHealthStatus(String rawStatus) {
        return switch (rawStatus) {
            case "UP" -> HealthStatus.UP;
            case "DOWN" -> HealthStatus.DOWN;
            case "OUT_OF_SERVICE" -> HealthStatus.OUT_OF_SERVICE;
            default -> HealthStatus.UNKNOWN;
        };
    }

    private String extractFailedComponents(JsonNode root) {
        JsonNode components = root.get("components");
        if (components == null || !components.isObject()) {
            return "";
        }
        List<String> failed = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> fields = components.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode compStatus = entry.getValue().get("status");
            if (compStatus != null && !"UP".equalsIgnoreCase(compStatus.asText())) {
                String info = entry.getKey() + "=" + compStatus.asText();
                JsonNode details = entry.getValue().get("details");
                if (details != null && details.has("error")) {
                    info += " (" + details.get("error").asText() + ")";
                }
                failed.add(info);
            }
        }
        return String.join(", ", failed);
    }

    private String safeMessage(Exception ex) {
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }

    private String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 3) + "...";
    }
}
