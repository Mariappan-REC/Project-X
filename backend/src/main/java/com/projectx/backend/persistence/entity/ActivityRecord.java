package com.projectx.backend.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Entity representing daily activity event counts (submissions, accepted, solved).
 * Enforces uniqueness across (account_id, activity_date, activity_type).
 */
@Entity
@Table(name = "activity_records", uniqueConstraints = {
        @UniqueConstraint(name = "uk_activity_account_date_type", columnNames = {"account_id", "activity_date", "activity_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActivityRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, foreignKey = @ForeignKey(name = "fk_activity_records_account"))
    private PlatformAccount account;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "activity_count", nullable = false)
    private int activityCount;

    @Column(name = "activity_type", nullable = false, length = 32)
    private String activityType;

    @Column(name = "source", length = 50)
    private String source;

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
        ActivityRecord that = (ActivityRecord) o;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return Objects.equals(account != null ? account.getId() : null,
                that.account != null ? that.account.getId() : null)
                && Objects.equals(activityDate, that.activityDate)
                && Objects.equals(activityType, that.activityType);
    }

    @Override
    public int hashCode() {
        if (id != null) return Objects.hash(id);
        return Objects.hash(account != null ? account.getId() : null, activityDate, activityType);
    }
}
