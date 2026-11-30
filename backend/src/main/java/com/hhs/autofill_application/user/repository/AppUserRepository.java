package com.hhs.autofill_application.user.repository;

import com.hhs.autofill_application.user.entity.AppUser;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT user FROM AppUser user WHERE user.id = :id")
    Optional<AppUser> findLockedForPolicyPackInstall(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM AppUser u
        WHERE u.id = :userId
        """)
    Optional<AppUser> findByIdForUpdate(@Param("userId") Long userId);
}
