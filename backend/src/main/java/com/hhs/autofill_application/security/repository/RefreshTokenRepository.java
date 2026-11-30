package com.hhs.autofill_application.security.repository;

import com.hhs.autofill_application.security.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    @Query("""
            SELECT token.session.id
            FROM RefreshToken token
            WHERE token.tokenHash = :hash
            """)
    Optional<String> findSessionIdByHash(@Param("hash") String hash);

    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
