package com.hhs.autofill_application.security.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
                // This API will use bearer tokens rather than login sessions.
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // We use Authorization headers, not cookie-based sessions.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(authorize -> authorize
                        // Common
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        // Authentication
                        .requestMatchers(
                                HttpMethod.POST,
                                "/auth/register",
                                "/auth/login",
                                "/auth/refresh",
                                "/auth/logout"
                        ).permitAll()

                        .requestMatchers(HttpMethod.GET, "/auth/me")
                        .authenticated()

                        // Autofill
                        .requestMatchers(HttpMethod.POST, "/autofill/resolve")
                        .hasAuthority("ROLE_USER")

                        .requestMatchers(HttpMethod.GET, "/autofill/data")
                        .hasAuthority("ROLE_USER")

                        // Autofill - Policy
                        .requestMatchers(
                                "/autofill/policies",
                                "/autofill/policies/**"
                        ).hasAuthority("ROLE_USER")

                        // Autofill - Profile
                        .requestMatchers(
                                HttpMethod.GET,
                                "/autofill/profiles"
                        ).hasAuthority("ROLE_USER")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/autofill/profiles"
                        ).hasAuthority("ROLE_USER")

                        .requestMatchers(
                                "/autofill/profiles/*/entries",
                                "/autofill/profiles/*/entries/*"
                        ).hasAuthority("ROLE_USER")

                        .requestMatchers(
                                "/autofill/profiles/*/configuration"
                        ).hasAuthority("ROLE_USER")

                        // Autofill - Data Versioning
                        .requestMatchers(
                                "/autofill/data/*/versions",
                                "/autofill/data/*/versions/current"
                        ).hasAuthority("ROLE_USER")

                        .requestMatchers(HttpMethod.PATCH, "/autofill/data/*/enabled")
                        .hasAuthority("ROLE_USER")

                        // Else
                        .anyRequest().denyAll()
                )

                // Use our database-backed OpaqueTokenIntrospector bean.
                // Spring Security handles Bearer token extraction and authentication.
                .oauth2ResourceServer(oauth2 ->
                        oauth2.opaqueToken(Customizer.withDefaults())
                );

        return http.build();
    }
}
