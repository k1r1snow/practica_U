package ru.nsuem.monitor.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.nsuem.monitor.model.HealthCheckRecord;

import java.time.Instant;
import java.util.List;

public interface HealthCheckRecordRepository extends JpaRepository<HealthCheckRecord, Long> {
    List<HealthCheckRecord> findByAppIdAndCheckedAtBetweenOrderByCheckedAtAsc(
            Long appId, Instant from, Instant to);

    List<HealthCheckRecord> findByCheckedAtBetweenOrderByCheckedAtAsc(
            Instant from, Instant to);
}
