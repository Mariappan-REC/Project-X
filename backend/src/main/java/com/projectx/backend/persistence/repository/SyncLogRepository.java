package com.projectx.backend.persistence.repository;

import com.projectx.backend.persistence.entity.SyncLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface SyncLogRepository extends JpaRepository<SyncLog, Long> {

    List<SyncLog> findByPlatformOrderByStartedAtDesc(String platform, Pageable pageable);

    List<SyncLog> findByAccountIdOrderByStartedAtDesc(Long accountId, Pageable pageable);

    List<SyncLog> findBySyncStatusOrderByStartedAtDesc(String syncStatus, Pageable pageable);

    long countByPlatform(String platform);

    long countBySyncStatus(String syncStatus);

    @Query(value = "SELECT l FROM SyncLog l LEFT JOIN FETCH l.account a " +
            "WHERE (:platform IS NULL OR l.platform = :platform) " +
            "AND (:syncStatus IS NULL OR l.syncStatus = :syncStatus) " +
            "AND (:eventType IS NULL OR l.eventType = :eventType) " +
            "AND (:from IS NULL OR l.startedAt >= :from) " +
            "AND (:to IS NULL OR l.startedAt <= :to) " +
            "ORDER BY l.startedAt DESC, l.id DESC",
            countQuery = "SELECT count(l) FROM SyncLog l " +
            "WHERE (:platform IS NULL OR l.platform = :platform) " +
            "AND (:syncStatus IS NULL OR l.syncStatus = :syncStatus) " +
            "AND (:eventType IS NULL OR l.eventType = :eventType) " +
            "AND (:from IS NULL OR l.startedAt >= :from) " +
            "AND (:to IS NULL OR l.startedAt <= :to)")
    Page<SyncLog> findFilteredSyncLogs(
            @Param("platform") String platform,
            @Param("syncStatus") String syncStatus,
            @Param("eventType") String eventType,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);
}
