package ru.nsuem.monitor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.nsuem.monitor.dto.AppCreateRequest;
import ru.nsuem.monitor.dto.AppResponse;
import ru.nsuem.monitor.dto.AppUpdateRequest;
import ru.nsuem.monitor.dto.HealthCheckResponse;
import ru.nsuem.monitor.model.MonitoredApp;
import ru.nsuem.monitor.service.HealthCheckScheduler;
import ru.nsuem.monitor.service.MonitoredAppService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/apps")
public class AdminAppController {

    private final MonitoredAppService appService;
    private final HealthCheckScheduler scheduler;

    public AdminAppController(MonitoredAppService appService, HealthCheckScheduler scheduler) {
        this.appService = appService;
        this.scheduler = scheduler;
    }

    @PostMapping
    public ResponseEntity<AppResponse> createApp(@Valid @RequestBody AppCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appService.createApp(request));
    }

    @GetMapping
    public ResponseEntity<List<AppResponse>> listApps() {
        return ResponseEntity.ok(appService.listApps());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AppResponse> getApp(@PathVariable Long id) {
        return ResponseEntity.ok(appService.getApp(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AppResponse> updateApp(
            @PathVariable Long id,
            @Valid @RequestBody AppUpdateRequest request) {
        return ResponseEntity.ok(appService.updateApp(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteApp(@PathVariable Long id) {
        appService.deleteApp(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/check")
    public ResponseEntity<HealthCheckResponse> triggerImmediateCheck(@PathVariable Long id) {
        MonitoredApp app = appService.findEntityById(id);
        return ResponseEntity.ok(scheduler.pollAndRecord(app));
    }
}
