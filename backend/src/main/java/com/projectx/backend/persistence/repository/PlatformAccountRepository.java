package com.projectx.backend.persistence.repository;

import com.projectx.backend.persistence.entity.PlatformAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlatformAccountRepository extends JpaRepository<PlatformAccount, Long> {

    Optional<PlatformAccount> findByPlatformAndUsername(String platform, String username);

    Optional<PlatformAccount> findByPlatformAndActiveTrue(String platform);

    List<PlatformAccount> findByPlatform(String platform);

    List<PlatformAccount> findByActiveTrue();

    boolean existsByPlatformAndUsername(String platform, String username);
}
