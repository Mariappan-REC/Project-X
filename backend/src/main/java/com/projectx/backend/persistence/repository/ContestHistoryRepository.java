package com.projectx.backend.persistence.repository;

import com.projectx.backend.persistence.entity.ContestHistory;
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
public interface ContestHistoryRepository extends JpaRepository<ContestHistory, Long> {

    List<ContestHistory> findByAccountIdOrderByContestDateAscContestTimestampAsc(Long accountId);

    Optional<ContestHistory> findByAccountIdAndContestCode(Long accountId, String contestCode);

    Optional<ContestHistory> findByAccountAndContestCode(
            com.projectx.backend.persistence.entity.PlatformAccount account, String contestCode);

    Optional<ContestHistory> findTopByAccountIdOrderByContestDateDescContestTimestampDesc(Long accountId);

    boolean existsByAccountIdAndContestCode(Long accountId, String contestCode);

    long countByAccountId(Long accountId);

    @Query(value = "SELECT c FROM ContestHistory c JOIN FETCH c.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:from IS NULL OR c.contestDate >= :from) " +
            "AND (:to IS NULL OR c.contestDate <= :to) " +
            "ORDER BY c.contestDate ASC, c.contestTimestamp ASC, c.id ASC",
            countQuery = "SELECT count(c) FROM ContestHistory c JOIN c.account a " +
            "WHERE (:platform IS NULL OR a.platform = :platform) " +
            "AND (:accountId IS NOT NULL OR a.active = true) " +
            "AND (:accountId IS NULL OR a.id = :accountId) " +
            "AND (:from IS NULL OR c.contestDate >= :from) " +
            "AND (:to IS NULL OR c.contestDate <= :to)")
    Page<ContestHistory> findFilteredContests(
            @Param("platform") String platform,
            @Param("accountId") Long accountId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);
}
