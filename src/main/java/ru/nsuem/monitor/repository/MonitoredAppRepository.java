package ru.nsuem.monitor.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.nsuem.monitor.model.MonitoredApp;

import java.util.List;
import java.util.Optional;

public interface MonitoredAppRepository extends JpaRepository<MonitoredApp, Long> {
    List<MonitoredApp> findByEnabledTrue();
    Optional<MonitoredApp> findByName(String name);
    boolean existsByName(String name);
}
