package ru.nsuem.monitor.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.nsuem.monitor.model.DowntimePeriod;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DowntimePeriodRepository extends JpaRepository<DowntimePeriod, Long> {

    Optional<DowntimePeriod> findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(Long appId);

    @Query("""
            SELECT d FROM DowntimePeriod d
            WHERE d.app.id = :appId
              AND d.startedAt < :to
              AND (d.endedAt IS NULL OR d.endedAt > :from)
            ORDER BY d.startedAt ASC
            """)
    List<DowntimePeriod> findOverlappingForApp(
            @Param("appId") Long appId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("""
            SELECT d FROM DowntimePeriod d
            JOIN FETCH d.app
            WHERE d.startedAt < :to
              AND (d.endedAt IS NULL OR d.endedAt > :from)
            ORDER BY d.startedAt ASC
            """)
    List<DowntimePeriod> findOverlappingAll(
            @Param("from") Instant from,
            @Param("to") Instant to);
}
