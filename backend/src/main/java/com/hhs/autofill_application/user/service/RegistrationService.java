package com.hhs.autofill_application.user.service;

import com.hhs.autofill_application.common.exception.EmailAlreadyRegisteredException;
import com.hhs.autofill_application.user.dto.RegisterRequest;
import com.hhs.autofill_application.user.dto.RegisterResponse;
import com.hhs.autofill_application.user.entity.AppUser;
import com.hhs.autofill_application.user.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationService {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            log.debug("Email {} is already registered", email);
            throw new EmailAlreadyRegisteredException();
        }

        AppUser user = new AppUser();
        user.setEmail(email);

        // The raw password is never assigned to a persistent entity.
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true); // Could turn this to email verification later

        try {
            // Flush now so a concurrent duplicate registration triggers
            // the database constraint before this method returns.
            AppUser saved = userRepository.saveAndFlush(user);

            return new RegisterResponse(saved.getId(), saved.getEmail());
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }
    }
}
