package ru.nsuem.monitor.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.nsuem.monitor.dto.DowntimesResponse;
import ru.nsuem.monitor.dto.HealthCheckResponse;
import ru.nsuem.monitor.dto.UptimeResponse;
import ru.nsuem.monitor.service.StatisticsService;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatisticsService statisticsService;

    public StatsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/uptime")
    public ResponseEntity<UptimeResponse> getUptime(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long appId) {
        return ResponseEntity.ok(statisticsService.getUptimeStats(from, to, appId));
    }

    @GetMapping("/downtimes")
    public ResponseEntity<DowntimesResponse> getDowntimes(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long appId) {
        return ResponseEntity.ok(statisticsService.getDowntimes(from, to, appId));
    }

    @GetMapping("/checks")
    public ResponseEntity<List<HealthCheckResponse>> getChecks(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long appId) {
        return ResponseEntity.ok(statisticsService.getChecks(from, to, appId));
    }
}
