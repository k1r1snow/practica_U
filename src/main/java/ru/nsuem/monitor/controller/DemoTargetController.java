package ru.nsuem.monitor.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Optional built-in target emulator enabled via monitor.demo.enabled=true.
 * Simulates Spring Boot Actuator Health endpoints in various healthy and failure modes
 * for local verification and demonstration.
 */
@RestController
@RequestMapping("/demo/target")
@ConditionalOnProperty(name = "monitor.demo.enabled", havingValue = "true")
public class DemoTargetController {

    private final AtomicReference<String> flakyMode = new AtomicReference<>("UP");

    @GetMapping(value = "/up/actuator/health", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> healthyService() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "components", Map.of(
                        "db", Map.of("status", "UP", "details", Map.of("database", "PostgreSQL", "validationQuery", "isValid()")),
                        "diskSpace", Map.of("status", "UP", "details", Map.of("free", 52428800000L, "threshold", 10485760L))
                )
        ));
    }

    @GetMapping(value = "/down/actuator/health", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> downService() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "status", "DOWN",
                "components", Map.of(
                        "db", Map.of("status", "DOWN", "details", Map.of("error", "org.postgresql.util.PSQLException: Connection refused")),
                        "diskSpace", Map.of("status", "UP")
                )
        ));
    }

    @GetMapping(value = "/error500/actuator/health", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> error500Service() {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Internal Server Error: upstream gateway failure");
    }

    @GetMapping(value = "/timeout/actuator/health", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> slowService() throws InterruptedException {
        Thread.sleep(3000);
        return ResponseEntity.ok(Map.of("status", "UP"));
    }

    @GetMapping(value = "/invalid/actuator/health", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> invalidFormatService() {
        return ResponseEntity.ok("<html><body>Unexpected HTML proxy page</body></html>");
    }

    @GetMapping("/flaky/actuator/health")
    public ResponseEntity<?> flakyService() throws InterruptedException {
        return switch (flakyMode.get()) {
            case "DOWN" -> downService();
            case "500" -> error500Service();
            case "TIMEOUT" -> slowService();
            case "INVALID" -> invalidFormatService();
            default -> healthyService();
        };
    }

    @PostMapping("/flaky/mode")
    public ResponseEntity<Map<String, String>> setFlakyMode(@RequestParam String mode) {
        String normalized = mode.trim().toUpperCase();
        flakyMode.set(normalized);
        return ResponseEntity.ok(Map.of("flakyMode", normalized));
    }
}
