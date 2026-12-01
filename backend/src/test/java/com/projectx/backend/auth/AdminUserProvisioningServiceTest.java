package com.projectx.backend.auth;

import com.projectx.backend.auth.service.AdminUserProvisioningService;
import com.projectx.backend.persistence.entity.User;
import com.projectx.backend.persistence.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminUserProvisioningServiceTest {

    @Test
    @DisplayName("Provisions admin with BCrypt hash when user is absent and password is provided")
    void testProvisionAdminWhenAbsent() {
        UserRepository repo = mock(UserRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(repo);

        PasswordEncoder encoder = mock(PasswordEncoder.class);
        Environment env = mock(Environment.class);

        when(repo.existsByEmailIgnoreCase("admin@example.com")).thenReturn(false);
        when(env.getProperty("PROJECTX_ADMIN_PASSWORD")).thenReturn("SecretAdminPass123");
        when(encoder.encode("SecretAdminPass123")).thenReturn("$2a$10$encodedHashSample");

        AdminUserProvisioningService service = new AdminUserProvisioningService(
                provider, encoder, env, "admin@example.com"
        );

        boolean result = service.provisionAdminIfAbsent();
        assertTrue(result);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(repo).save(captor.capture());

        User saved = captor.getValue();
        assertEquals("admin@example.com", saved.getEmail());
        assertEquals("$2a$10$encodedHashSample", saved.getPasswordHash());
    }

    @Test
    @DisplayName("Preserves existing user and does not overwrite password on restart")
    void testPreservesExistingUserOnRestart() {
        UserRepository repo = mock(UserRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(repo);

        PasswordEncoder encoder = mock(PasswordEncoder.class);
        Environment env = mock(Environment.class);

        when(repo.existsByEmailIgnoreCase("admin@example.com")).thenReturn(true);

        AdminUserProvisioningService service = new AdminUserProvisioningService(
                provider, encoder, env, "admin@example.com"
        );

        boolean result = service.provisionAdminIfAbsent();
        assertTrue(result);
        verify(repo, never()).save(any());
        verify(encoder, never()).encode(any());
    }
}
