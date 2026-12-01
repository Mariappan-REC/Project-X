package com.projectx.backend.persistence.repository;

import com.projectx.backend.persistence.entity.ActivityRecord;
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
public interface ActivityRecordRepository extends JpaRepository<ActivityRecord, Long> {

    List<ActivityRecord> findByAccountIdAndActivityDateBetweenOrderByActivityDateAsc(
            Long accountId, LocalDate startDate, LocalDate endDate);

    List<ActivityRecord> findByAccountIdAndActivityTypeOrderByActivityDateAsc(
            Long accountId, String activityType);

    List<ActivityRecord> findByAccountOrderByActivityDateAsc(
            com.projectx.backend.persistence.entity.PlatformAccount account);

    Optional<ActivityRecord> findByAccountIdAndActivityDateAndActivityType(
            Long accountId, LocalDate activityDate, String activityType);

    Optional<ActivityRecord> findByAccountAndActivityDateAndActivityType(
            com.projectx.backend.persistence.entity.PlatformAccount account, LocalDate activityDate, String activityType);

    boolean existsByAccountIdAndActivityDateAndActivityType(
            Long accountId, LocalDate activityDate, String activityType);

    long countByAccountId(Long accountId);

    @Query(value = "SELECT r FROM ActivityRecord r JOIN FETCH r.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:activityType IS NULL OR r.activityType = :activityType) " +
            "AND (:from IS NULL OR r.activityDate >= :from) " +
            "AND (:to IS NULL OR r.activityDate <= :to) " +
            "ORDER BY r.activityDate ASC, r.id ASC",
            countQuery = "SELECT count(r) FROM ActivityRecord r JOIN r.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:activityType IS NULL OR r.activityType = :activityType) " +
            "AND (:from IS NULL OR r.activityDate >= :from) " +
            "AND (:to IS NULL OR r.activityDate <= :to)")
    Page<ActivityRecord> findFilteredActivity(
            @Param("platform") String platform,
            @Param("accountId") Long accountId,
            @Param("activityType") String activityType,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);

    @Query("SELECT COUNT(DISTINCT r.activityDate) FROM ActivityRecord r JOIN r.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:activityType IS NULL OR r.activityType = :activityType) " +
            "AND (:from IS NULL OR r.activityDate >= :from) " +
            "AND (:to IS NULL OR r.activityDate <= :to)")
    long countUnifiedActiveDays(
            @Param("platform") String platform,
            @Param("accountId") Long accountId,
            @Param("activityType") String activityType,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("SELECT r FROM ActivityRecord r JOIN FETCH r.account a " +
            "WHERE a.active = true " +
            "AND (:platform IS NULL OR a.platform = :platform) " +
            "AND (:activityType IS NULL OR r.activityType = :activityType) " +
            "AND (:from IS NULL OR r.activityDate >= :from) " +
            "AND (:to IS NULL OR r.activityDate <= :to) " +
            "ORDER BY r.activityDate ASC")
    List<ActivityRecord> findActiveActivityRecords(
            @Param("platform") String platform,
            @Param("activityType") String activityType,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
