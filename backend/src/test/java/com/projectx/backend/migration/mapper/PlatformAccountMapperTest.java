package com.projectx.backend.migration.mapper;

import com.projectx.backend.persistence.entity.PlatformAccount;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlatformAccountMapperTest {

    private final PlatformAccountMapper mapper = new PlatformAccountMapper();

    @Test
    @DisplayName("Maps account with uppercase platform and default URLs")
    void testToEntitySuccess() {
        PlatformAccount acc = mapper.toEntity("leetcode", "coder_lc", null, null, "https://avatar.png", "India", "College");
        assertEquals("LEETCODE", acc.getPlatform());
        assertEquals("coder_lc", acc.getUsername());
        assertEquals("https://leetcode.com/coder_lc", acc.getProfileUrl());
        assertEquals("https://avatar.png", acc.getAvatarUrl());
        assertEquals("India", acc.getCountry());
        assertEquals("College", acc.getInstitution());
        assertTrue(acc.isActive());
    }

    @Test
    @DisplayName("Rejects blank platform or username")
    void testBlankPlatformOrUsername() {
        assertThrows(IllegalArgumentException.class, () -> mapper.toEntity("", "user", null, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> mapper.toEntity("LEETCODE", "   ", null, null, null, null, null));
    }
}
