package com.projectx.backend.auth;

import com.projectx.backend.auth.service.ProjectXUserDetailsService;
import com.projectx.backend.persistence.entity.User;
import com.projectx.backend.persistence.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectXUserDetailsServiceTest {

    @Test
    @DisplayName("Authorized administrator email loads valid UserDetails with ROLE_ADMIN")
    void testLoadAuthorizedAdminSuccess() {
        UserRepository repo = mock(UserRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(repo);

        PasswordEncoder encoder = mock(PasswordEncoder.class);
        Environment env = mock(Environment.class);

        User user = User.builder()
                .id(1L)
                .email("admin@example.com")
                .passwordHash("$2a$10$hashedPasswordSample")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        when(repo.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(user));

        ProjectXUserDetailsService service = new ProjectXUserDetailsService(provider, encoder, env, "admin@example.com");
        UserDetails details = service.loadUserByUsername("admin@example.com");

        assertNotNull(details);
        assertEquals("admin@example.com", details.getUsername());
        assertEquals("$2a$10$hashedPasswordSample", details.getPassword());
        assertTrue(details.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    @DisplayName("Unauthorized email is rejected with UsernameNotFoundException")
    void testRejectUnauthorizedEmail() {
        @SuppressWarnings("unchecked")
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        Environment env = mock(Environment.class);

        ProjectXUserDetailsService service = new ProjectXUserDetailsService(provider, encoder, env, "admin@example.com");

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("attacker@example.com"));
    }

    @Test
    @DisplayName("Blank or null email is rejected with UsernameNotFoundException")
    void testRejectBlankEmail() {
        @SuppressWarnings("unchecked")
        ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        Environment env = mock(Environment.class);

        ProjectXUserDetailsService service = new ProjectXUserDetailsService(provider, encoder, env, "admin@example.com");

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("   "));
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(null));
    }
}
