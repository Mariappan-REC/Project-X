package com.projectx.backend.auth.service;

import com.projectx.backend.persistence.entity.User;
import com.projectx.backend.persistence.repository.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * Single-user UserDetailsService for Project X.
 * Authorizes exclusively the configured administrator email (via PROJECTX_ADMIN_EMAIL / projectx.admin.email).
 * Supports both database-backed (MySQL/JPA) and standalone memory profiles.
 */
@Service
public class ProjectXUserDetailsService implements UserDetailsService {

    private final ObjectProvider<UserRepository> userRepositoryProvider;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final String authorizedAdminEmail;

    public ProjectXUserDetailsService(ObjectProvider<UserRepository> userRepositoryProvider,
                                     PasswordEncoder passwordEncoder,
                                     Environment environment,
                                     @Value("${projectx.admin.email:admin@example.com}") String adminEmail) {
        this.userRepositoryProvider = userRepositoryProvider;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.authorizedAdminEmail = (adminEmail != null && !adminEmail.isBlank()) ? adminEmail.trim().toLowerCase() : "admin@example.com";
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        if (email == null || email.isBlank()) {
            throw new UsernameNotFoundException("Email cannot be blank");
        }

        String normalizedEmail = email.trim().toLowerCase();
        if (!normalizedEmail.equalsIgnoreCase(authorizedAdminEmail)) {
            throw new UsernameNotFoundException("Unauthorized administrator account: " + normalizedEmail);
        }

        UserRepository repo = userRepositoryProvider.getIfAvailable();
        if (repo != null) {
            User user = repo.findByEmailIgnoreCase(normalizedEmail)
                    .orElseThrow(() -> new UsernameNotFoundException("Administrator user record not found: " + normalizedEmail));

            return new org.springframework.security.core.userdetails.User(
                    user.getEmail(),
                    user.getPasswordHash(),
                    Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN"))
            );
        }

        // Standalone JSON mode without database: resolve password from environment
        String adminPassword = resolveAdminPassword();
        if (adminPassword == null || adminPassword.isBlank()) {
            throw new UsernameNotFoundException("Administrator password not configured in environment");
        }

        return new org.springframework.security.core.userdetails.User(
                normalizedEmail,
                passwordEncoder.encode(adminPassword),
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
    }

    private String resolveAdminPassword() {
        String pass = environment.getProperty("PROJECTX_ADMIN_PASSWORD");
        if (pass != null && !pass.isBlank()) return pass;
        pass = System.getProperty("PROJECTX_ADMIN_PASSWORD");
        if (pass != null && !pass.isBlank()) return pass;
        pass = System.getenv("PROJECTX_ADMIN_PASSWORD");
        return pass;
    }
}
