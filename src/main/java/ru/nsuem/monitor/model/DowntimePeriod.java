package ru.nsuem.monitor.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "downtime_periods",
        indexes = {
                @Index(name = "idx_downtime_app_start", columnList = "app_id, started_at"),
                @Index(name = "idx_downtime_app_end", columnList = "app_id, ended_at")
        }
)
public class DowntimePeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "app_id", nullable = false)
    private MonitoredApp app;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", nullable = false, length = 32)
    private FailureCategory failureCategory;

    @Column(name = "last_error_message", length = 1000)
    private String lastErrorMessage;

    @Column(name = "failed_checks_count", nullable = false)
    private int failedChecksCount = 1;

    public DowntimePeriod() {
    }

    public DowntimePeriod(MonitoredApp app, Instant startedAt, FailureCategory failureCategory, String lastErrorMessage) {
        this.app = app;
        this.startedAt = startedAt;
        this.failureCategory = failureCategory;
        this.lastErrorMessage = lastErrorMessage;
        this.failedChecksCount = 1;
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

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Instant endedAt) {
        this.endedAt = endedAt;
    }

    public FailureCategory getFailureCategory() {
        return failureCategory;
    }

    public void setFailureCategory(FailureCategory failureCategory) {
        this.failureCategory = failureCategory;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    public void setLastErrorMessage(String lastErrorMessage) {
        this.lastErrorMessage = lastErrorMessage;
    }

    public int getFailedChecksCount() {
        return failedChecksCount;
    }

    public void setFailedChecksCount(int failedChecksCount) {
        this.failedChecksCount = failedChecksCount;
    }

    public void incrementFailedChecks() {
        this.failedChecksCount++;
    }
}
