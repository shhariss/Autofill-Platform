package com.hhs.autofill_application.security.repository;

import com.hhs.autofill_application.security.entity.AccessToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccessTokenRepository extends JpaRepository<AccessToken, Long> {
    Optional<AccessToken> findByTokenHash(String tokenHash);
}
