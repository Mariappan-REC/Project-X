package com.projectx.backend.auth.service;

import com.projectx.backend.persistence.entity.User;
import com.projectx.backend.persistence.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service responsible for idempotent initialization of the single authorized administrator account.
 * Reads PROJECTX_ADMIN_PASSWORD from the environment/system properties for initial provisioning.
 * Never resets or overwrites an already established administrator password on restart.
 */
@Slf4j
@Service
public class AdminUserProvisioningService implements ApplicationRunner {

    private final ObjectProvider<UserRepository> userRepositoryProvider;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final String adminEmail;

    public AdminUserProvisioningService(ObjectProvider<UserRepository> userRepositoryProvider,
                                       PasswordEncoder passwordEncoder,
                                       Environment environment,
                                       @Value("${projectx.admin.email:admin@example.com}") String adminEmail) {
        this.userRepositoryProvider = userRepositoryProvider;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.adminEmail = (adminEmail != null && !adminEmail.isBlank()) ? adminEmail.trim().toLowerCase() : "admin@example.com";
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        provisionAdminIfAbsent();
    }

    @Transactional
    public synchronized boolean provisionAdminIfAbsent() {
        UserRepository repo = userRepositoryProvider.getIfAvailable();
        if (repo == null) {
            log.info("Database persistence is disabled in current profile; admin DB provisioning skipped.");
            return false;
        }

        if (repo.existsByEmailIgnoreCase(adminEmail)) {
            log.info("Administrator account '{}' already provisioned. Preserving existing credentials.", adminEmail);
            return true;
        }

        String initialPassword = resolveAdminPassword();
        if (initialPassword == null || initialPassword.isBlank()) {
            log.warn("Administrator account '{}' is not yet provisioned and PROJECTX_ADMIN_PASSWORD was not supplied in the environment. Provisioning deferred.", adminEmail);
            return false;
        }

        String passwordHash = passwordEncoder.encode(initialPassword);
        User adminUser = User.builder()
                .email(adminEmail)
                .passwordHash(passwordHash)
                .build();

        repo.save(adminUser);
        log.info("Successfully provisioned primary administrator account '{}' with BCrypt password hash.", adminEmail);
        return true;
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
