package com.hhs.autofill_application.security.entity;

import com.hhs.autofill_application.common.util.InternalOnly;
import com.hhs.autofill_application.security.common.SecurityConstants;
import com.hhs.autofill_application.user.entity.AppUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(
        name = "access_token",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_access_token_hash",
                        columnNames = "token_hash"
                )
        },
        indexes = {
                @Index(
                        name = "idx_access_token_session",
                        columnList = "session_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class AccessToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, length = SecurityConstants.ACCESS_TOKEN_HASH_LENGTH)
    private String tokenHash;

    // Groups tokens issued by the same login session.
    // Refresh and logout will use this identifier.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AuthSession session;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant revokedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
