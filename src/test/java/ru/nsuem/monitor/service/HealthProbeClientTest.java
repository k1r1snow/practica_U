package ru.nsuem.monitor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.nsuem.monitor.model.FailureCategory;
import ru.nsuem.monitor.model.HealthCheckRecord;
import ru.nsuem.monitor.model.HealthStatus;
import ru.nsuem.monitor.model.MonitoredApp;

import static org.assertj.core.api.Assertions.assertThat;

class HealthProbeClientTest {

    private HealthProbeClient client;

    @BeforeEach
    void setUp() {
        client = new HealthProbeClient(new ObjectMapper());
    }

    @Test
    void analyzeUpResponseWithActuatorComponents() {
        HealthCheckRecord rec = new HealthCheckRecord();
        String body = """
                {
                  "status": "UP",
                  "components": {
                    "db": {"status": "UP", "details": {"database": "PostgreSQL"}},
                    "diskSpace": {"status": "UP"}
                  }
                }
                """;

        client.analyzeResponse(rec, 200, body);

        assertThat(rec.isAvailable()).isTrue();
        assertThat(rec.getStatus()).isEqualTo(HealthStatus.UP);
        assertThat(rec.getFailureCategory()).isEqualTo(FailureCategory.NONE);
        assertThat(rec.getErrorMessage()).isNull();
    }

    @Test
    void analyzeActuatorDownResponseOnHttp503() {
        HealthCheckRecord rec = new HealthCheckRecord();
        String body = """
                {
                  "status": "DOWN",
                  "components": {
                    "db": {"status": "DOWN", "details": {"error": "Connection refused"}}
                  }
                }
                """;

        client.analyzeResponse(rec, 503, body);

        assertThat(rec.isAvailable()).isFalse();
        assertThat(rec.getStatus()).isEqualTo(HealthStatus.DOWN);
        assertThat(rec.getFailureCategory()).isEqualTo(FailureCategory.REPORTED_DOWN);
        assertThat(rec.getErrorMessage()).contains("db=DOWN").contains("Connection refused");
    }

    @Test
    void analyzeHttp500WithoutActuatorPayload() {
        HealthCheckRecord rec = new HealthCheckRecord();
        client.analyzeResponse(rec, 500, "Internal Server Error");

        assertThat(rec.isAvailable()).isFalse();
        assertThat(rec.getFailureCategory()).isEqualTo(FailureCategory.HTTP_5XX);
    }

    @Test
    void analyzeHttp404EndpointNotFound() {
        HealthCheckRecord rec = new HealthCheckRecord();
        client.analyzeResponse(rec, 404, "Not Found");

        assertThat(rec.isAvailable()).isFalse();
        assertThat(rec.getFailureCategory()).isEqualTo(FailureCategory.HTTP_4XX);
    }

    @Test
    void analyzeInvalidResponseFormatOnHttp200() {
        HealthCheckRecord rec = new HealthCheckRecord();
        client.analyzeResponse(rec, 200, "<html>Welcome</html>");

        assertThat(rec.isAvailable()).isFalse();
        assertThat(rec.getFailureCategory()).isEqualTo(FailureCategory.INVALID_RESPONSE);
    }

    @Test
    void probeUnreachablePortYieldsConnectionError() {
        MonitoredApp app = new MonitoredApp("unreachable-app", "http://127.0.0.1:1/actuator/health", null, 1000, true);
        HealthCheckRecord rec = client.probe(app);

        assertThat(rec.isAvailable()).isFalse();
        assertThat(rec.getStatus()).isEqualTo(HealthStatus.DOWN);
        assertThat(rec.getFailureCategory()).isEqualTo(FailureCategory.CONNECTION_ERROR);
        assertThat(rec.getErrorMessage()).contains("Connection failed");
    }
}
