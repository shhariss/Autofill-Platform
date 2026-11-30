package com.hhs.autofill_application.security.repository;

import com.hhs.autofill_application.security.entity.AuthSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT session
            FROM AuthSession session
            WHERE session.id = :id
            """)
    Optional<AuthSession> findLockedById(@Param("id") String id);

    boolean existsByIdAndRevokedAtIsNullAndExpiresAtAfter(
            String id,
            Instant time
    );
}
