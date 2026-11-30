package com.hhs.autofill_application.autofill.profile.repository;

import com.hhs.autofill_application.autofill.profile.entity.AutofillProfile;
import com.hhs.autofill_application.autofill.profile.enums.ProfileScope;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface AutofillProfileRepository extends JpaRepository<AutofillProfile, Long> {
    @EntityGraph(attributePaths = "websiteOrigins")
    List<AutofillProfile> findByUser_IdOrderByIdAsc(Long userId);

    Optional<AutofillProfile> findByIdAndUser_Id(Long id, Long userId);

    boolean existsByUser_IdAndNormalizedName(Long userId, String normalizedName);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p
        FROM AutofillProfile p
        WHERE p.id = :profileId AND p.user.id = :userId
        """)
    Optional<AutofillProfile> findOwnedForUpdate(
            @Param("profileId") Long profileId,
            @Param("userId") Long userId
    );

    boolean existsByUser_IdAndEnabledTrueAndScopeAndIdNot(Long userId, ProfileScope scope, Long profileId);

    @Query("""
        SELECT COUNT(DISTINCT p.id)
        FROM AutofillProfile p
        JOIN p.websiteOrigins origin
        WHERE p.user.id = :userId
          AND p.enabled = true
          AND p.scope = :scope
          AND p.id <> :profileId
          AND origin IN :origins
        """)
    long countConflictingWebsiteProfiles(
            @Param("userId") Long userId,
            @Param("scope") ProfileScope scope,
            @Param("profileId") Long profileId,
            @Param("origins") Set<String> origins
    );

    @Query("""
        SELECT DISTINCT p
        FROM AutofillProfile p
        LEFT JOIN p.websiteOrigins origin
        WHERE p.user.id = :userId
          AND p.enabled = true
          AND (
                p.scope = :globalScope
                OR (
                    p.scope = :websiteScope
                    AND origin = :pageOrigin
                )
          )
        """)
    List<AutofillProfile> findEligibleProfiles(
            @Param("userId") Long userId,
            @Param("pageOrigin") String pageOrigin,
            @Param("globalScope") ProfileScope globalScope,
            @Param("websiteScope") ProfileScope websiteScope
    );
}
