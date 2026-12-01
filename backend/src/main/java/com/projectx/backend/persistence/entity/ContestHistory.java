package com.projectx.backend.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Entity representing historical contest participation and rating shifts (LeetCode, CodeChef).
 * Uses stable platform contest identifier to prevent duplicate records per account.
 */
@Entity
@Table(name = "contest_history", uniqueConstraints = {
        @UniqueConstraint(name = "uk_contest_account_code", columnNames = {"account_id", "contest_code"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContestHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, foreignKey = @ForeignKey(name = "fk_contest_history_account"))
    private PlatformAccount account;

    @Column(name = "contest_code", nullable = false, length = 100)
    private String contestCode;

    @Column(name = "contest_name", nullable = false, length = 255)
    private String contestName;

    @Column(name = "contest_date")
    private LocalDate contestDate;

    @Column(name = "contest_timestamp")
    private Instant contestTimestamp;

    @Column(name = "contest_rank")
    private Integer contestRank;

    @Column(name = "rating_before")
    private Double ratingBefore;

    @Column(name = "rating_after")
    private Double ratingAfter;

    @Column(name = "rating_change")
    private Double ratingChange;

    @Column(name = "is_rated")
    private Boolean rated;

    public Boolean isRated() {
        return rated;
    }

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
        ContestHistory that = (ContestHistory) o;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return Objects.equals(account != null ? account.getId() : null,
                that.account != null ? that.account.getId() : null)
                && Objects.equals(contestCode, that.contestCode);
    }

    @Override
    public int hashCode() {
        if (id != null) return Objects.hash(id);
        return Objects.hash(account != null ? account.getId() : null, contestCode);
    }
}
