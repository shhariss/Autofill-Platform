package com.hhs.autofill_application.security.entity;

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
        name = "auth_session",
        indexes = {
                @Index(
                        name = "idx_auth_session_user",
                        columnList = "user_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class AuthSession {
    @Id
    @Column(length = SecurityConstants.AUTH_SESSION_ID_LENGTH, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant revokedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
