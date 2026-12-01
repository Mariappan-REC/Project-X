package com.projectx.backend.migration.mapper;

import com.projectx.backend.persistence.entity.PlatformAccount;
import org.springframework.stereotype.Component;

/**
 * Mapper for creating PlatformAccount entities from legacy JSON configurations and statistics.
 */
@Component
public class PlatformAccountMapper {

    public PlatformAccount toEntity(String platform, String username, String displayName, 
                                   String profileUrl, String avatarUrl, String country, String institution) {
        if (platform == null || platform.trim().isEmpty()) {
            throw new IllegalArgumentException("Platform must not be blank");
        }
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username must not be blank");
        }

        String normalizedPlatform = platform.trim().toUpperCase();
        String normalizedUsername = username.trim();

        // Default profile URL if none provided
        String resolvedProfileUrl = profileUrl;
        if (resolvedProfileUrl == null || resolvedProfileUrl.trim().isEmpty()) {
            switch (normalizedPlatform) {
                case "LEETCODE" -> resolvedProfileUrl = "https://leetcode.com/" + normalizedUsername;
                case "GEEKSFORGEEKS" -> resolvedProfileUrl = "https://www.geeksforgeeks.org/user/" + normalizedUsername + "/";
                case "CODECHEF" -> resolvedProfileUrl = "https://www.codechef.com/users/" + normalizedUsername;
                default -> resolvedProfileUrl = null;
            }
        }

        return PlatformAccount.builder()
                .platform(normalizedPlatform)
                .username(normalizedUsername)
                .displayName(displayName != null && !displayName.trim().isEmpty() ? displayName.trim() : null)
                .profileUrl(resolvedProfileUrl)
                .avatarUrl(avatarUrl != null && !avatarUrl.trim().isEmpty() ? avatarUrl.trim() : null)
                .country(country != null && !country.trim().isEmpty() ? country.trim() : null)
                .institution(institution != null && !institution.trim().isEmpty() ? institution.trim() : null)
                .active(true)
                .build();
    }
}
