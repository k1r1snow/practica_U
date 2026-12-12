package ru.nsuem.monitor.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nsuem.monitor.dto.AppCreateRequest;
import ru.nsuem.monitor.dto.AppResponse;
import ru.nsuem.monitor.dto.AppUpdateRequest;
import ru.nsuem.monitor.model.MonitoredApp;
import ru.nsuem.monitor.repository.MonitoredAppRepository;

import java.util.List;

@Service
public class MonitoredAppService {

    private final MonitoredAppRepository appRepository;

    public MonitoredAppService(MonitoredAppRepository appRepository) {
        this.appRepository = appRepository;
    }

    @Transactional
    public AppResponse createApp(AppCreateRequest request) {
        if (appRepository.existsByName(request.name())) {
            throw new ConflictException("Application with name '" + request.name() + "' already exists");
        }

        MonitoredApp app = new MonitoredApp(
                request.name().trim(),
                request.healthUrl().trim(),
                request.description(),
                request.timeoutMs() != null ? request.timeoutMs() : 5000,
                request.enabled() != null ? request.enabled() : true
        );
        return toResponse(appRepository.save(app));
    }

    @Transactional(readOnly = true)
    public List<AppResponse> listApps() {
        return appRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AppResponse getApp(Long id) {
        return toResponse(findEntityById(id));
    }

    @Transactional(readOnly = true)
    public MonitoredApp findEntityById(Long id) {
        return appRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));
    }

    @Transactional
    public AppResponse updateApp(Long id, AppUpdateRequest request) {
        MonitoredApp app = findEntityById(id);

        if (request.name() != null && !request.name().isBlank()) {
            String newName = request.name().trim();
            if (!newName.equals(app.getName()) && appRepository.existsByName(newName)) {
                throw new ConflictException("Application with name '" + newName + "' already exists");
            }
            app.setName(newName);
        }
        if (request.healthUrl() != null && !request.healthUrl().isBlank()) {
            app.setHealthUrl(request.healthUrl().trim());
        }
        if (request.description() != null) {
            app.setDescription(request.description());
        }
        if (request.timeoutMs() != null) {
            app.setTimeoutMs(request.timeoutMs());
        }
        if (request.enabled() != null) {
            app.setEnabled(request.enabled());
        }

        return toResponse(appRepository.save(app));
    }

    @Transactional
    public void deleteApp(Long id) {
        MonitoredApp app = findEntityById(id);
        appRepository.delete(app);
    }

    public AppResponse toResponse(MonitoredApp app) {
        return new AppResponse(
                app.getId(),
                app.getName(),
                app.getHealthUrl(),
                app.getDescription(),
                app.getTimeoutMs(),
                app.isEnabled(),
                app.getCreatedAt(),
                app.getUpdatedAt());
    }
}
