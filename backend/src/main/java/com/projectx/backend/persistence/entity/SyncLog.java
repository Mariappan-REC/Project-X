package com.projectx.backend.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;

/**
 * Entity logging synchronization attempts with external platform APIs.
 * Supports nullable account for logging failures before account registration.
 * Never stores passwords, tokens, cookies, or secrets.
 */
@Entity
@Table(name = "sync_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", foreignKey = @ForeignKey(name = "fk_sync_logs_account"))
    private PlatformAccount account;

    @Column(name = "platform", nullable = false, length = 32)
    private String platform;

    @Column(name = "sync_status", nullable = false, length = 32)
    private String syncStatus;

    @Builder.Default
    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType = "LIVE_SYNC";

    @Column(name = "provider_used", length = 100)
    private String providerUsed;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SyncLog syncLog = (SyncLog) o;
        return Objects.equals(id, syncLog.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
