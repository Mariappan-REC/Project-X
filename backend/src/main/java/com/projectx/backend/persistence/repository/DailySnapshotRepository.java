package com.projectx.backend.persistence.repository;

import com.projectx.backend.persistence.entity.DailySnapshot;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DailySnapshotRepository extends JpaRepository<DailySnapshot, Long> {

    Optional<DailySnapshot> findTopByAccountIdOrderBySnapshotDateDesc(Long accountId);

    Optional<DailySnapshot> findByAccountIdAndSnapshotDate(Long accountId, LocalDate snapshotDate);

    Optional<DailySnapshot> findByAccountAndSnapshotDate(com.projectx.backend.persistence.entity.PlatformAccount account, LocalDate snapshotDate);

    List<DailySnapshot> findByAccountIdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
            Long accountId, LocalDate startDate, LocalDate endDate);

    boolean existsByAccountIdAndSnapshotDate(Long accountId, LocalDate snapshotDate);

    long countByAccountId(Long accountId);

    @Query("SELECT s FROM DailySnapshot s WHERE s.account.platform = :platform ORDER BY s.snapshotDate DESC")
    List<DailySnapshot> findLatestByPlatform(@Param("platform") String platform);

    @Query(value = "SELECT s FROM DailySnapshot s JOIN FETCH s.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:from IS NULL OR s.snapshotDate >= :from) " +
            "AND (:to IS NULL OR s.snapshotDate <= :to) " +
            "ORDER BY s.snapshotDate ASC, s.observedAt ASC",
            countQuery = "SELECT count(s) FROM DailySnapshot s JOIN s.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:from IS NULL OR s.snapshotDate >= :from) " +
            "AND (:to IS NULL OR s.snapshotDate <= :to)")
    Page<DailySnapshot> findFilteredSnapshots(
            @Param("platform") String platform,
            @Param("accountId") Long accountId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);

    @Query("SELECT s FROM DailySnapshot s JOIN FETCH s.account a " +
            "WHERE a.active = true " +
            "AND (:platform IS NULL OR a.platform = :platform) " +
            "AND (:from IS NULL OR s.snapshotDate >= :from) " +
            "AND (:to IS NULL OR s.snapshotDate <= :to) " +
            "ORDER BY s.snapshotDate ASC, a.platform ASC")
    List<DailySnapshot> findActiveProgressSnapshots(
            @Param("platform") String platform,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
