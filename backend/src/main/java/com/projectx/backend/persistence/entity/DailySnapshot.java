package com.projectx.backend.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Entity representing daily aggregated metrics per platform account.
 * Enforces one snapshot per account per snapshot date (Asia/Kolkata boundary).
 * Preserves nullable metrics to differentiate unknown vs zero.
 */
@Entity
@Table(name = "daily_snapshots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_daily_snapshots_account_date", columnNames = {"account_id", "snapshot_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailySnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, foreignKey = @ForeignKey(name = "fk_daily_snapshots_account"))
    private PlatformAccount account;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "total_solved")
    private Integer totalSolved;

    @Column(name = "easy_solved")
    private Integer easySolved;

    @Column(name = "medium_solved")
    private Integer mediumSolved;

    @Column(name = "hard_solved")
    private Integer hardSolved;

    @Column(name = "basic_solved")
    private Integer basicSolved;

    @Column(name = "school_solved")
    private Integer schoolSolved;

    @Column(name = "coding_score")
    private Integer codingScore;

    @Column(name = "monthly_score")
    private Integer monthlyScore;

    @Column(name = "contest_rating")
    private Double contestRating;

    @Column(name = "highest_rating")
    private Double highestRating;

    @Column(name = "global_rank")
    private Integer globalRank;

    @Column(name = "country_rank")
    private Integer countryRank;

    @Column(name = "institute_rank")
    private Integer instituteRank;

    @Column(name = "stars", length = 20)
    private String stars;

    @Column(name = "division", length = 20)
    private String division;

    @Column(name = "accepted_submissions")
    private Integer acceptedSubmissions;

    @Column(name = "total_submissions")
    private Integer totalSubmissions;

    @Column(name = "acceptance_rate")
    private Double acceptanceRate;

    @Column(name = "current_streak")
    private Integer currentStreak;

    @Column(name = "max_streak")
    private Integer maxStreak;

    @Column(name = "total_active_days")
    private Integer totalActiveDays;

    @Column(name = "metric_coverage_start")
    private LocalDate metricCoverageStart;

    @Column(name = "metric_coverage_end")
    private LocalDate metricCoverageEnd;

    @Builder.Default
    @Column(name = "provenance", nullable = false, length = 32)
    private String provenance = "LIVE";

    @Column(name = "migration_origin", length = 64)
    private String migrationOrigin;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DailySnapshot that = (DailySnapshot) o;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return Objects.equals(account != null ? account.getId() : null,
                that.account != null ? that.account.getId() : null)
                && Objects.equals(snapshotDate, that.snapshotDate);
    }

    @Override
    public int hashCode() {
        if (id != null) return Objects.hash(id);
        return Objects.hash(account != null ? account.getId() : null, snapshotDate);
    }
}
