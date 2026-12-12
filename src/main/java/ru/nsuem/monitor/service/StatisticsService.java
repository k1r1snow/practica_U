package ru.nsuem.monitor.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nsuem.monitor.dto.AppUptimeDto;
import ru.nsuem.monitor.dto.DowntimeIntervalDto;
import ru.nsuem.monitor.dto.DowntimesResponse;
import ru.nsuem.monitor.dto.FailureBreakdownDto;
import ru.nsuem.monitor.dto.HealthCheckResponse;
import ru.nsuem.monitor.dto.UptimeResponse;
import ru.nsuem.monitor.model.DowntimePeriod;
import ru.nsuem.monitor.model.FailureCategory;
import ru.nsuem.monitor.model.HealthCheckRecord;
import ru.nsuem.monitor.model.MonitoredApp;
import ru.nsuem.monitor.repository.DowntimePeriodRepository;
import ru.nsuem.monitor.repository.HealthCheckRecordRepository;
import ru.nsuem.monitor.repository.MonitoredAppRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class StatisticsService {

    private final MonitoredAppRepository appRepository;
    private final HealthCheckRecordRepository checkRepository;
    private final DowntimePeriodRepository downtimeRepository;
    private final HealthCheckScheduler scheduler;

    public StatisticsService(
            MonitoredAppRepository appRepository,
            HealthCheckRecordRepository checkRepository,
            DowntimePeriodRepository downtimeRepository,
            HealthCheckScheduler scheduler) {
        this.appRepository = appRepository;
        this.checkRepository = checkRepository;
        this.downtimeRepository = downtimeRepository;
        this.scheduler = scheduler;
    }

    @Transactional(readOnly = true)
    public UptimeResponse getUptimeStats(Instant from, Instant to, Long appId) {
        validatePeriod(from, to);

        List<MonitoredApp> apps = resolveApps(appId);
        long totalPeriodSeconds = Duration.between(from, to).getSeconds();
        Instant now = Instant.now();

        List<AppUptimeDto> appStats = new ArrayList<>();
        double uptimeSum = 0.0;

        for (MonitoredApp app : apps) {
            List<HealthCheckRecord> checks =
                    checkRepository.findByAppIdAndCheckedAtBetweenOrderByCheckedAtAsc(app.getId(), from, to);
            List<DowntimePeriod> periods =
                    downtimeRepository.findOverlappingForApp(app.getId(), from, to);

            long totalChecks = checks.size();
            long successfulChecks = checks.stream().filter(HealthCheckRecord::isAvailable).count();
            long failedChecks = totalChecks - successfulChecks;

            Map<FailureCategory, Long> failedChecksByCategory = new EnumMap<>(FailureCategory.class);
            for (HealthCheckRecord c : checks) {
                if (!c.isAvailable()) {
                    failedChecksByCategory.merge(c.getFailureCategory(), 1L, Long::sum);
                }
            }

            Map<FailureCategory, Long> periodsByCategory = new EnumMap<>(FailureCategory.class);
            Map<FailureCategory, Long> downtimeSecondsByCategory = new EnumMap<>(FailureCategory.class);

            long downtimeSeconds = 0;
            int overlappingCount = 0;
            for (DowntimePeriod p : periods) {
                long clipped = calculateClippedDurationSeconds(p, from, to, now);
                if (clipped >= 0) {
                    overlappingCount++;
                    downtimeSeconds += clipped;
                    periodsByCategory.merge(p.getFailureCategory(), 1L, Long::sum);
                    downtimeSecondsByCategory.merge(p.getFailureCategory(), clipped, Long::sum);
                }
            }

            downtimeSeconds = Math.min(downtimeSeconds, totalPeriodSeconds);
            long uptimeSeconds = Math.max(0L, totalPeriodSeconds - downtimeSeconds);
            double uptimePct = computeUptimePercentage(totalPeriodSeconds, downtimeSeconds);

            List<FailureBreakdownDto> breakdown = buildFailureBreakdown(
                    failedChecksByCategory, periodsByCategory, downtimeSecondsByCategory);

            appStats.add(new AppUptimeDto(
                    app.getId(),
                    app.getName(),
                    app.getHealthUrl(),
                    uptimePct,
                    totalPeriodSeconds,
                    uptimeSeconds,
                    downtimeSeconds,
                    totalChecks,
                    successfulChecks,
                    failedChecks,
                    overlappingCount,
                    breakdown));

            uptimeSum += uptimePct;
        }

        double overallUptime = appStats.isEmpty()
                ? 100.0
                : roundTwoDecimals(uptimeSum / appStats.size());

        return new UptimeResponse(from, to, totalPeriodSeconds, overallUptime, appStats);
    }

    @Transactional(readOnly = true)
    public DowntimesResponse getDowntimes(Instant from, Instant to, Long appId) {
        validatePeriod(from, to);

        if (appId != null && !appRepository.existsById(appId)) {
            throw new ResourceNotFoundException("Application not found with id: " + appId);
        }

        Instant now = Instant.now();
        List<DowntimePeriod> periods = appId != null
                ? downtimeRepository.findOverlappingForApp(appId, from, to)
                : downtimeRepository.findOverlappingAll(from, to);

        List<HealthCheckRecord> checks = appId != null
                ? checkRepository.findByAppIdAndCheckedAtBetweenOrderByCheckedAtAsc(appId, from, to)
                : checkRepository.findByCheckedAtBetweenOrderByCheckedAtAsc(from, to);

        Map<FailureCategory, Long> failedChecksByCategory = new EnumMap<>(FailureCategory.class);
        for (HealthCheckRecord c : checks) {
            if (!c.isAvailable()) {
                failedChecksByCategory.merge(c.getFailureCategory(), 1L, Long::sum);
            }
        }

        Map<FailureCategory, Long> periodsByCategory = new EnumMap<>(FailureCategory.class);
        Map<FailureCategory, Long> downtimeSecondsByCategory = new EnumMap<>(FailureCategory.class);

        List<DowntimeIntervalDto> intervals = new ArrayList<>();
        long totalDowntimeSeconds = 0;

        for (DowntimePeriod p : periods) {
            Instant effectiveStart = p.getStartedAt().isBefore(from) ? from : p.getStartedAt();
            boolean ongoing = p.getEndedAt() == null;
            Instant rawEnd = ongoing ? (to.isBefore(now) ? to : now) : p.getEndedAt();
            Instant effectiveEnd = rawEnd.isAfter(to) ? to : rawEnd;

            if (effectiveEnd.isBefore(effectiveStart)) {
                continue;
            }

            long durationSec = Duration.between(effectiveStart, effectiveEnd).getSeconds();
            totalDowntimeSeconds += durationSec;
            periodsByCategory.merge(p.getFailureCategory(), 1L, Long::sum);
            downtimeSecondsByCategory.merge(p.getFailureCategory(), durationSec, Long::sum);

            intervals.add(new DowntimeIntervalDto(
                    p.getId(),
                    p.getApp().getId(),
                    p.getApp().getName(),
                    effectiveStart,
                    ongoing ? null : effectiveEnd,
                    ongoing,
                    durationSec,
                    p.getFailureCategory(),
                    p.getLastErrorMessage(),
                    p.getFailedChecksCount()));
        }

        List<FailureBreakdownDto> breakdown = buildFailureBreakdown(
                failedChecksByCategory, periodsByCategory, downtimeSecondsByCategory);

        return new DowntimesResponse(
                from,
                to,
                appId,
                intervals.size(),
                totalDowntimeSeconds,
                breakdown,
                intervals);
    }

    @Transactional(readOnly = true)
    public List<HealthCheckResponse> getChecks(Instant from, Instant to, Long appId) {
        validatePeriod(from, to);

        if (appId != null && !appRepository.existsById(appId)) {
            throw new ResourceNotFoundException("Application not found with id: " + appId);
        }

        List<HealthCheckRecord> records = appId != null
                ? checkRepository.findByAppIdAndCheckedAtBetweenOrderByCheckedAtAsc(appId, from, to)
                : checkRepository.findByCheckedAtBetweenOrderByCheckedAtAsc(from, to);

        return records.stream().map(scheduler::toResponse).toList();
    }

    static double computeUptimePercentage(long totalSeconds, long downtimeSeconds) {
        if (totalSeconds <= 0) {
            return 100.0;
        }
        long clampedDowntime = Math.max(0L, Math.min(downtimeSeconds, totalSeconds));
        double pct = ((double) (totalSeconds - clampedDowntime) / (double) totalSeconds) * 100.0;
        return roundTwoDecimals(pct);
    }

    private long calculateClippedDurationSeconds(
            DowntimePeriod period, Instant from, Instant to, Instant now) {
        Instant effectiveStart = period.getStartedAt().isBefore(from) ? from : period.getStartedAt();
        Instant rawEnd = period.getEndedAt() == null
                ? (to.isBefore(now) ? to : now)
                : period.getEndedAt();
        Instant effectiveEnd = rawEnd.isAfter(to) ? to : rawEnd;

        if (effectiveEnd.isBefore(effectiveStart)) {
            return -1L;
        }
        return Duration.between(effectiveStart, effectiveEnd).getSeconds();
    }

    private List<FailureBreakdownDto> buildFailureBreakdown(
            Map<FailureCategory, Long> failedChecksByCategory,
            Map<FailureCategory, Long> periodsByCategory,
            Map<FailureCategory, Long> downtimeSecondsByCategory) {

        List<FailureBreakdownDto> list = new ArrayList<>();
        for (FailureCategory category : FailureCategory.values()) {
            if (category == FailureCategory.NONE) {
                continue;
            }
            long checks = failedChecksByCategory.getOrDefault(category, 0L);
            long periods = periodsByCategory.getOrDefault(category, 0L);
            long seconds = downtimeSecondsByCategory.getOrDefault(category, 0L);
            if (checks > 0 || periods > 0 || seconds > 0) {
                list.add(new FailureBreakdownDto(category, checks, periods, seconds));
            }
        }
        list.sort(Comparator.comparingLong(FailureBreakdownDto::downtimeSeconds).reversed()
                .thenComparingLong(FailureBreakdownDto::failedChecksCount).reversed());
        return list;
    }

    private List<MonitoredApp> resolveApps(Long appId) {
        if (appId != null) {
            MonitoredApp app = appRepository.findById(appId)
                    .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + appId));
            return List.of(app);
        }
        return appRepository.findAll();
    }

    private void validatePeriod(Instant from, Instant to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Parameters 'from' and 'to' are required (ISO-8601 UTC)");
        }
        if (!to.isAfter(from)) {
            throw new IllegalArgumentException("Parameter 'to' must be strictly after 'from'");
        }
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
