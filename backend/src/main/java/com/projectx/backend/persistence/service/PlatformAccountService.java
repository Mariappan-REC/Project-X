package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Service managing PlatformAccount persistence and active state lifecycle.
 * Strictly guarantees that at most one account per platform is active at any time,
 * while safely preserving historical accounts and their associated records.
 */
@Slf4j
@Service
@Profile({"mysql", "test-jpa"})
@RequiredArgsConstructor
public class PlatformAccountService {

    private final PlatformAccountRepository accountRepo;

    /**
     * Finds or creates an account and ensures it is the sole active account for the platform.
     * If the account already exists, updates changed profile metadata.
     */
    @Transactional
    public PlatformAccount syncActiveAccount(String platform, String username, String displayName,
                                            String profileUrl, String avatarUrl, String country, String institution) {
        if (platform == null || platform.trim().isEmpty()) {
            throw new IllegalArgumentException("Platform must not be blank");
        }
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username must not be blank");
        }

        String normPlatform = platform.trim().toUpperCase();
        String normUsername = username.trim();

        // 1. Deactivate any OTHER active accounts for this platform to enforce single active account
        List<PlatformAccount> existingActive = accountRepo.findByPlatform(normPlatform);
        for (PlatformAccount acc : existingActive) {
            if (acc.isActive() && !acc.getUsername().equalsIgnoreCase(normUsername)) {
                log.info("Deactivating previous account '{}' on platform '{}' (preserved in database)", acc.getUsername(), normPlatform);
                acc.setActive(false);
                accountRepo.save(acc);
            }
        }

        // 2. Find or create the target account
        Optional<PlatformAccount> targetOpt = accountRepo.findByPlatformAndUsername(normPlatform, normUsername);
        if (targetOpt.isPresent()) {
            PlatformAccount existing = targetOpt.get();
            boolean changed = false;

            if (displayName != null && !displayName.trim().isEmpty() && !Objects.equals(displayName.trim(), existing.getDisplayName())) {
                existing.setDisplayName(displayName.trim());
                changed = true;
            }
            if (profileUrl != null && !profileUrl.trim().isEmpty() && !Objects.equals(profileUrl.trim(), existing.getProfileUrl())) {
                existing.setProfileUrl(profileUrl.trim());
                changed = true;
            }
            if (avatarUrl != null && !avatarUrl.trim().isEmpty() && !Objects.equals(avatarUrl.trim(), existing.getAvatarUrl())) {
                existing.setAvatarUrl(avatarUrl.trim());
                changed = true;
            }
            if (country != null && !country.trim().isEmpty() && !Objects.equals(country.trim(), existing.getCountry())) {
                existing.setCountry(country.trim());
                changed = true;
            }
            if (institution != null && !institution.trim().isEmpty() && !Objects.equals(institution.trim(), existing.getInstitution())) {
                existing.setInstitution(institution.trim());
                changed = true;
            }

            if (!existing.isActive()) {
                existing.setActive(true);
                changed = true;
            }

            if (changed) {
                log.info("Updated profile metadata for account '{}:{}'", normPlatform, normUsername);
                return accountRepo.save(existing);
            }
            return existing;
        } else {
            // Default profile URL if none provided
            String resolvedProfileUrl = profileUrl;
            if (resolvedProfileUrl == null || resolvedProfileUrl.trim().isEmpty()) {
                switch (normPlatform) {
                    case "LEETCODE" -> resolvedProfileUrl = "https://leetcode.com/" + normUsername;
                    case "GEEKSFORGEEKS" -> resolvedProfileUrl = "https://www.geeksforgeeks.org/user/" + normUsername + "/";
                    case "CODECHEF" -> resolvedProfileUrl = "https://www.codechef.com/users/" + normUsername;
                    default -> resolvedProfileUrl = null;
                }
            }

            PlatformAccount newAccount = PlatformAccount.builder()
                    .platform(normPlatform)
                    .username(normUsername)
                    .displayName(displayName != null && !displayName.trim().isEmpty() ? displayName.trim() : normUsername)
                    .profileUrl(resolvedProfileUrl)
                    .avatarUrl(avatarUrl != null && !avatarUrl.trim().isEmpty() ? avatarUrl.trim() : null)
                    .country(country != null && !country.trim().isEmpty() ? country.trim() : null)
                    .institution(institution != null && !institution.trim().isEmpty() ? institution.trim() : null)
                    .active(true)
                    .build();

            log.info("Persisting newly configured personal account '{}:{}'", normPlatform, normUsername);
            return accountRepo.save(newAccount);
        }
    }

    /**
     * Marks an account as inactive when reset, while strictly preserving its historical records.
     */
    @Transactional
    public void deactivateAccount(String platform, String username) {
        if (platform == null || username == null) return;
        accountRepo.findByPlatformAndUsername(platform.trim().toUpperCase(), username.trim())
                .ifPresent(acc -> {
                    if (acc.isActive()) {
                        acc.setActive(false);
                        accountRepo.save(acc);
                        log.info("Marked account '{}:{}' inactive (history preserved)", platform, username);
                    }
                });
    }

    public Optional<PlatformAccount> findActiveAccount(String platform) {
        if (platform == null) return Optional.empty();
        return accountRepo.findByPlatform(platform.trim().toUpperCase()).stream()
                .filter(PlatformAccount::isActive)
                .findFirst();
    }
}
