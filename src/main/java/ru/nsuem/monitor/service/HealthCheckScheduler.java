package ru.nsuem.monitor.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nsuem.monitor.dto.HealthCheckResponse;
import ru.nsuem.monitor.model.DowntimePeriod;
import ru.nsuem.monitor.model.HealthCheckRecord;
import ru.nsuem.monitor.model.MonitoredApp;
import ru.nsuem.monitor.repository.DowntimePeriodRepository;
import ru.nsuem.monitor.repository.HealthCheckRecordRepository;
import ru.nsuem.monitor.repository.MonitoredAppRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Periodically polls all enabled monitored applications according to cron schedule
 * and maintains health check history and downtime periods in the database.
 */
@Service
public class HealthCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckScheduler.class);

    private final MonitoredAppRepository appRepository;
    private final HealthCheckRecordRepository healthCheckRepository;
    private final DowntimePeriodRepository downtimeRepository;
    private final HealthProbeClient probeClient;

    public HealthCheckScheduler(
            MonitoredAppRepository appRepository,
            HealthCheckRecordRepository healthCheckRepository,
            DowntimePeriodRepository downtimeRepository,
            HealthProbeClient probeClient) {
        this.appRepository = appRepository;
        this.healthCheckRepository = healthCheckRepository;
        this.downtimeRepository = downtimeRepository;
        this.probeClient = probeClient;
    }

    @Scheduled(cron = "${monitor.scheduler.cron:0 * * * * *}")
    public void scheduledPoll() {
        List<MonitoredApp> apps = appRepository.findByEnabledTrue();
        if (apps.isEmpty()) {
            return;
        }
        log.debug("Starting scheduled health check cycle for {} applications", apps.size());
        for (MonitoredApp app : apps) {
            try {
                pollAndRecord(app);
            } catch (Exception ex) {
                log.error("Failed to record health check for app '{}': {}", app.getName(), ex.getMessage(), ex);
            }
        }
    }

    @Transactional
    public HealthCheckResponse pollAndRecord(MonitoredApp app) {
        HealthCheckRecord record = probeClient.probe(app);
        HealthCheckRecord saved = healthCheckRepository.save(record);
        updateDowntimeState(app, saved);

        log.info("Health check [app={}, status={}, available={}, category={}, http={}, timeMs={}]",
                app.getName(), saved.getStatus(), saved.isAvailable(),
                saved.getFailureCategory(), saved.getHttpStatus(), saved.getResponseTimeMs());

        return toResponse(saved);
    }

    @Transactional
    public HealthCheckRecord saveCheckAndUpdateDowntime(MonitoredApp app, HealthCheckRecord record) {
        record.setApp(app);
        HealthCheckRecord saved = healthCheckRepository.save(record);
        updateDowntimeState(app, saved);
        return saved;
    }

    private void updateDowntimeState(MonitoredApp app, HealthCheckRecord record) {
        Optional<DowntimePeriod> activeOpt =
                downtimeRepository.findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(app.getId());
        Instant checkTime = record.getCheckedAt();

        if (record.isAvailable()) {
            if (activeOpt.isPresent()) {
                DowntimePeriod active = activeOpt.get();
                active.setEndedAt(checkTime);
                downtimeRepository.save(active);
                log.info("Closed downtime period #{} for app '{}' at {}", active.getId(), app.getName(), checkTime);
            }
            return;
        }

        // Application is unavailable
        if (activeOpt.isPresent()) {
            DowntimePeriod active = activeOpt.get();
            if (active.getFailureCategory() == record.getFailureCategory()) {
                active.incrementFailedChecks();
                active.setLastErrorMessage(record.getErrorMessage());
                downtimeRepository.save(active);
            } else {
                // Close previous downtime segment and start a new one with the new failure category
                active.setEndedAt(checkTime);
                downtimeRepository.save(active);

                DowntimePeriod next = new DowntimePeriod(
                        app, checkTime, record.getFailureCategory(), record.getErrorMessage());
                downtimeRepository.save(next);
            }
        } else {
            DowntimePeriod opened = new DowntimePeriod(
                    app, checkTime, record.getFailureCategory(), record.getErrorMessage());
            downtimeRepository.save(opened);
            log.warn("Opened downtime period for app '{}' (category={}): {}",
                    app.getName(), record.getFailureCategory(), record.getErrorMessage());
        }
    }

    public HealthCheckResponse toResponse(HealthCheckRecord r) {
        return new HealthCheckResponse(
                r.getId(),
                r.getApp().getId(),
                r.getApp().getName(),
                r.getCheckedAt(),
                r.getStatus(),
                r.isAvailable(),
                r.getHttpStatus(),
                r.getResponseTimeMs(),
                r.getFailureCategory(),
                r.getErrorMessage(),
                r.getRawDetails());
    }
}
