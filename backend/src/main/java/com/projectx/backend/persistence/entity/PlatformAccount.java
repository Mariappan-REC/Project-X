package com.projectx.backend.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;

/**
 * Entity representing an external coding platform profile (LeetCode, GFG, CodeChef).
 * Enforces uniqueness on (platform, username) and supports one active profile per platform.
 */
@Entity
@Table(name = "platform_accounts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_platform_account_username", columnNames = {"platform", "username"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "platform", nullable = false, length = 32)
    private String platform;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "display_name", length = 150)
    private String displayName;

    @Column(name = "profile_url", length = 500)
    private String profileUrl;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "institution", length = 255)
    private String institution;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "active_platform", insertable = false, updatable = false)
    private String activePlatform;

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
        PlatformAccount that = (PlatformAccount) o;
        return Objects.equals(platform, that.platform) && Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(platform, username);
    }
}
