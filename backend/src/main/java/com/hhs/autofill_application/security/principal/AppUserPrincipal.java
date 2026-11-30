package com.hhs.autofill_application.security.principal;

import com.hhs.autofill_application.user.entity.AppUser;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@NullMarked
public final class AppUserPrincipal implements UserDetails, CredentialsContainer {
    @Getter
    private final Long id;

    private final String email;
    private final boolean enabled;

    @Nullable
    private String passwordHash;

    public AppUserPrincipal(AppUser user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.enabled = user.isEnabled();
        this.passwordHash = user.getPasswordHash();
    }

    @Override
    public String getUsername() {
        // Spring Security calls this "username", but our login uses email.
        return email;
    }

    @Override
    public @Nullable String getPassword() {
        return passwordHash;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // All registered accounts currently have the same basic authority.
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public void eraseCredentials() {
        // Once authentication succeeds, don't retain the password hash
        // unnecessarily in the authentication principal.
        passwordHash = null;
    }
}
