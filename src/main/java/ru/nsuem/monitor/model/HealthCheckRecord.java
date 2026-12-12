package ru.nsuem.monitor.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "health_checks",
        indexes = {
                @Index(name = "idx_health_checks_app_time", columnList = "app_id, checked_at"),
                @Index(name = "idx_health_checks_category", columnList = "failure_category")
        }
)
public class HealthCheckRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "app_id", nullable = false)
    private MonitoredApp app;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private HealthStatus status;

    @Column(nullable = false)
    private boolean available;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "response_time_ms", nullable = false)
    private long responseTimeMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", nullable = false, length = 32)
    private FailureCategory failureCategory;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "raw_details", columnDefinition = "TEXT")
    private String rawDetails;

    public HealthCheckRecord() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public MonitoredApp getApp() {
        return app;
    }

    public void setApp(MonitoredApp app) {
        this.app = app;
    }

    public Instant getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(Instant checkedAt) {
        this.checkedAt = checkedAt;
    }

    public HealthStatus getStatus() {
        return status;
    }

    public void setStatus(HealthStatus status) {
        this.status = status;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public Integer getHttpStatus() {
        return httpStatus;
    }

    public void setHttpStatus(Integer httpStatus) {
        this.httpStatus = httpStatus;
    }

    public long getResponseTimeMs() {
        return responseTimeMs;
    }

    public void setResponseTimeMs(long responseTimeMs) {
        this.responseTimeMs = responseTimeMs;
    }

    public FailureCategory getFailureCategory() {
        return failureCategory;
    }

    public void setFailureCategory(FailureCategory failureCategory) {
        this.failureCategory = failureCategory;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getRawDetails() {
        return rawDetails;
    }

    public void setRawDetails(String rawDetails) {
        this.rawDetails = rawDetails;
    }
}
