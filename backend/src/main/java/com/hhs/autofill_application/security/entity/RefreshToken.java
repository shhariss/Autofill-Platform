package com.hhs.autofill_application.security.entity;

import com.hhs.autofill_application.common.util.InternalOnly;
import com.hhs.autofill_application.security.common.SecurityConstants;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(
        name = "refresh_token",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_refresh_token_hash",
                        columnNames = "token_hash"
                )
        },
        indexes = {
                @Index(
                        name = "idx_refresh_token_session",
                        columnList = "session_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AuthSession session;

    @Column(name = "token_hash", nullable = false, length = SecurityConstants.REFRESH_TOKEN_HASH_LENGTH)
    private String tokenHash;

    // Null means the token has not been used for rotation.
    private Instant consumedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
