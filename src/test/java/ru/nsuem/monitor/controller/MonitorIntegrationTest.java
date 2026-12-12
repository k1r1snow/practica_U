package ru.nsuem.monitor.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.nsuem.monitor.model.FailureCategory;
import ru.nsuem.monitor.model.HealthCheckRecord;
import ru.nsuem.monitor.model.HealthStatus;
import ru.nsuem.monitor.model.MonitoredApp;
import ru.nsuem.monitor.repository.DowntimePeriodRepository;
import ru.nsuem.monitor.repository.HealthCheckRecordRepository;
import ru.nsuem.monitor.repository.MonitoredAppRepository;
import ru.nsuem.monitor.service.HealthCheckScheduler;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MonitorIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MonitoredAppRepository appRepository;

    @Autowired
    private HealthCheckRecordRepository checkRepository;

    @Autowired
    private DowntimePeriodRepository downtimeRepository;

    @Autowired
    private HealthCheckScheduler scheduler;

    @BeforeEach
    void cleanDb() {
        downtimeRepository.deleteAll();
        checkRepository.deleteAll();
        appRepository.deleteAll();
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        String body = """
                {"username":"%s","password":"%s"}
                """.formatted(username, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    @Test
    void securityRoleSeparation_enforcesAdminAndUserAccess() throws Exception {
        // Unauthenticated request -> 401
        mockMvc.perform(get("/api/admin/apps"))
                .andExpect(status().isUnauthorized());

        String adminToken = loginAndGetToken("admin", "admin123");
        String viewerToken = loginAndGetToken("viewer", "viewer123");

        String createPayload = """
                {
                  "name": "billing-service",
                  "healthUrl": "http://localhost:%d/demo/target/up/actuator/health",
                  "timeoutMs": 2000
                }
                """.formatted(port);

        // Regular user cannot create apps -> 403
        mockMvc.perform(post("/api/admin/apps")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden());

        // Admin creates app -> 201
        mockMvc.perform(post("/api/admin/apps")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("billing-service"));

        // Viewer can read stats -> 200
        Instant from = Instant.now().minus(1, ChronoUnit.HOURS);
        Instant to = Instant.now();
        mockMvc.perform(get("/api/stats/uptime")
                        .header("Authorization", "Bearer " + viewerToken)
                        .param("from", from.toString())
                        .param("to", to.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applications[0].appName").value("billing-service"));
    }

    @Test
    void liveProbing_distinguishesUpDownHttp5xxTimeoutAndInvalidResponse() throws Exception {
        String adminToken = loginAndGetToken("admin", "admin123");

        MonitoredApp upApp = appRepository.save(new MonitoredApp(
                "demo-up", "http://localhost:" + port + "/demo/target/up/actuator/health", "UP target", 2000, true));
        MonitoredApp downApp = appRepository.save(new MonitoredApp(
                "demo-down", "http://localhost:" + port + "/demo/target/down/actuator/health", "DOWN target", 2000, true));
        MonitoredApp err500App = appRepository.save(new MonitoredApp(
                "demo-500", "http://localhost:" + port + "/demo/target/error500/actuator/health", "500 target", 2000, true));
        MonitoredApp invalidApp = appRepository.save(new MonitoredApp(
                "demo-invalid", "http://localhost:" + port + "/demo/target/invalid/actuator/health", "Invalid JSON", 2000, true));
        MonitoredApp timeoutApp = appRepository.save(new MonitoredApp(
                "demo-timeout", "http://localhost:" + port + "/demo/target/timeout/actuator/health", "Slow target", 700, true));

        mockMvc.perform(post("/api/admin/apps/" + upApp.getId() + "/check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.failureCategory").value("NONE"));

        mockMvc.perform(post("/api/admin/apps/" + downApp.getId() + "/check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.failureCategory").value("REPORTED_DOWN"));

        mockMvc.perform(post("/api/admin/apps/" + err500App.getId() + "/check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.failureCategory").value("HTTP_5XX"));

        mockMvc.perform(post("/api/admin/apps/" + invalidApp.getId() + "/check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.failureCategory").value("INVALID_RESPONSE"));

        mockMvc.perform(post("/api/admin/apps/" + timeoutApp.getId() + "/check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.failureCategory").value("TIMEOUT"));
    }

    @Test
    void statisticsCalculation_computesExactUptimeAndDowntimePeriods() throws Exception {
        String viewerToken = loginAndGetToken("viewer", "viewer123");

        MonitoredApp app = appRepository.save(new MonitoredApp(
                "orders-api", "http://orders.local/actuator/health", "Orders microservice", 3000, true));

        Instant base = Instant.parse("2026-12-10T10:00:00Z");

        // 10:00 UP
        scheduler.saveCheckAndUpdateDowntime(app, makeCheck(base, true, HealthStatus.UP, FailureCategory.NONE, null));
        // 10:10 DOWN (REPORTED_DOWN) -> starts downtime 1
        scheduler.saveCheckAndUpdateDowntime(app, makeCheck(base.plusSeconds(600), false, HealthStatus.DOWN, FailureCategory.REPORTED_DOWN, "DB down"));
        // 10:15 DOWN (REPORTED_DOWN) -> extends downtime 1
        scheduler.saveCheckAndUpdateDowntime(app, makeCheck(base.plusSeconds(900), false, HealthStatus.DOWN, FailureCategory.REPORTED_DOWN, "DB still down"));
        // 10:20 UP -> closes downtime 1 (duration = 600s = 10m)
        scheduler.saveCheckAndUpdateDowntime(app, makeCheck(base.plusSeconds(1200), true, HealthStatus.UP, FailureCategory.NONE, null));
        // 10:40 TIMEOUT -> starts downtime 2
        scheduler.saveCheckAndUpdateDowntime(app, makeCheck(base.plusSeconds(2400), false, HealthStatus.DOWN, FailureCategory.TIMEOUT, "Read timed out"));
        // 10:45 UP -> closes downtime 2 (duration = 300s = 5m)
        scheduler.saveCheckAndUpdateDowntime(app, makeCheck(base.plusSeconds(2700), true, HealthStatus.UP, FailureCategory.NONE, null));

        // Period: 10:00 to 11:00 (3600s), total downtime = 900s -> uptime = 75.00%
        Instant from = base;
        Instant to = base.plusSeconds(3600);

        mockMvc.perform(get("/api/stats/uptime")
                        .header("Authorization", "Bearer " + viewerToken)
                        .param("from", from.toString())
                        .param("to", to.toString())
                        .param("appId", app.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applications[0].uptimePercentage").value(75.0))
                .andExpect(jsonPath("$.applications[0].downtimeSeconds").value(900))
                .andExpect(jsonPath("$.applications[0].uptimeSeconds").value(2700))
                .andExpect(jsonPath("$.applications[0].totalChecks").value(6))
                .andExpect(jsonPath("$.applications[0].failedChecks").value(3))
                .andExpect(jsonPath("$.applications[0].failureBreakdown.length()").value(2));

        MvcResult dtResult = mockMvc.perform(get("/api/stats/downtimes")
                        .header("Authorization", "Bearer " + viewerToken)
                        .param("from", from.toString())
                        .param("to", to.toString())
                        .param("appId", app.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIntervals").value(2))
                .andExpect(jsonPath("$.totalDowntimeSeconds").value(900))
                .andExpect(jsonPath("$.downtimes[0].failureCategory").value("REPORTED_DOWN"))
                .andExpect(jsonPath("$.downtimes[0].durationSeconds").value(600))
                .andExpect(jsonPath("$.downtimes[1].failureCategory").value("TIMEOUT"))
                .andExpect(jsonPath("$.downtimes[1].durationSeconds").value(300))
                .andReturn();

        assertThat(dtResult.getResponse().getContentAsString()).contains("DB still down");
    }

    private HealthCheckRecord makeCheck(
            Instant time, boolean available, HealthStatus status, FailureCategory category, String error) {
        HealthCheckRecord r = new HealthCheckRecord();
        r.setCheckedAt(time);
        r.setAvailable(available);
        r.setStatus(status);
        r.setHttpStatus(available ? 200 : 503);
        r.setResponseTimeMs(42);
        r.setFailureCategory(category);
        r.setErrorMessage(error);
        return r;
    }
}
