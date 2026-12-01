package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class PlatformAccountServiceTest {

    @Autowired
    private PlatformAccountService accountService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Test
    @DisplayName("Should create a new active account with profile metadata")
    void testCreateNewAccount() {
        PlatformAccount acc = accountService.syncActiveAccount(
                "LEETCODE", "tourist", "Tourist", "https://leetcode.com/tourist",
                "https://avatar.com/tourist.png", "India", "IIT");

        assertNotNull(acc.getId());
        assertEquals("LEETCODE", acc.getPlatform());
        assertEquals("tourist", acc.getUsername());
        assertEquals("Tourist", acc.getDisplayName());
        assertTrue(acc.isActive());

        Optional<PlatformAccount> found = accountRepo.findByPlatformAndUsername("LEETCODE", "tourist");
        assertTrue(found.isPresent());
        assertTrue(found.get().isActive());
    }

    @Test
    @DisplayName("Should update existing account metadata without changing ID")
    void testUpdateExistingAccount() {
        PlatformAccount acc1 = accountService.syncActiveAccount(
                "CODECHEF", "coder_cc", "Sample Coder", "https://codechef.com/users/coder_cc",
                null, "India", null);

        Long originalId = acc1.getId();

        PlatformAccount updated = accountService.syncActiveAccount(
                "CODECHEF", "coder_cc", "Sample Coder Updated", "https://codechef.com/users/coder_cc",
                "https://avatar.com/new.png", "India", "Tech Institute");

        assertEquals(originalId, updated.getId());
        assertEquals("Sample Coder Updated", updated.getDisplayName());
        assertEquals("https://avatar.com/new.png", updated.getAvatarUrl());
        assertEquals("Tech Institute", updated.getInstitution());
        assertTrue(updated.isActive());
    }

    @Test
    @DisplayName("Account switching should deactivate previous active account while preserving both")
    void testAccountSwitchingDeactivatesPrevious() {
        PlatformAccount accA = accountService.syncActiveAccount(
                "GEEKSFORGEEKS", "user_alpha", "Alpha", null, null, null, null);
        assertTrue(accA.isActive());

        // Now user switches handle to user_beta
        PlatformAccount accB = accountService.syncActiveAccount(
                "GEEKSFORGEEKS", "user_beta", "Beta", null, null, null, null);

        assertTrue(accB.isActive());
        assertEquals("user_beta", accB.getUsername());

        // Refresh accA from repository
        PlatformAccount refreshedA = accountRepo.findByPlatformAndUsername("GEEKSFORGEEKS", "user_alpha").orElseThrow();
        assertFalse(refreshedA.isActive(), "Previous account must be marked inactive");

        // Verify only 1 active account exists for GEEKSFORGEEKS
        Optional<PlatformAccount> active = accountRepo.findByPlatformAndActiveTrue("GEEKSFORGEEKS");
        assertTrue(active.isPresent());
        assertEquals("user_beta", active.get().getUsername());

        // Verify total accounts in platform
        List<PlatformAccount> allGfg = accountRepo.findByPlatform("GEEKSFORGEEKS");
        assertEquals(2, allGfg.size(), "Both accounts must remain preserved in database");
    }

    @Test
    @DisplayName("Deactivate account should mark inactive without deleting")
    void testDeactivateAccount() {
        accountService.syncActiveAccount("LEETCODE", "active_user", "Active", null, null, null, null);
        assertTrue(accountRepo.findByPlatformAndUsername("LEETCODE", "active_user").orElseThrow().isActive());

        accountService.deactivateAccount("LEETCODE", "active_user");

        PlatformAccount acc = accountRepo.findByPlatformAndUsername("LEETCODE", "active_user").orElseThrow();
        assertFalse(acc.isActive());
    }

    @Test
    @DisplayName("Should reject blank platform or username")
    void testBlankInputsThrow() {
        assertThrows(IllegalArgumentException.class, () -> accountService.syncActiveAccount("", "user", null, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> accountService.syncActiveAccount("LEETCODE", "   ", null, null, null, null, null));
    }
}
