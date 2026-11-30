package com.hhs.autofill_application.autofill.profile.service;

import com.hhs.autofill_application.autofill.common.SiteOriginNormalizer;
import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.profile.common.ProfileConstants;
import com.hhs.autofill_application.autofill.profile.dto.ConfigureProfileRequest;
import com.hhs.autofill_application.autofill.profile.dto.CreateProfileRequest;
import com.hhs.autofill_application.autofill.profile.dto.ProfileResponse;
import com.hhs.autofill_application.autofill.profile.entity.AutofillProfile;
import com.hhs.autofill_application.autofill.profile.enums.ProfileScope;
import com.hhs.autofill_application.autofill.profile.repository.AutofillProfileRepository;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import com.hhs.autofill_application.common.exception.ResourceNotFoundException;
import com.hhs.autofill_application.user.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AutofillProfileManagementService {
    private final AutofillProfileRepository profileRepository;
    private final AppUserRepository userRepository;
    private final SiteOriginNormalizer siteOriginNormalizer;

    @Transactional(readOnly = true)
    public List<ProfileResponse> list(AutofillContext context) {
        return profileRepository
                .findByUser_IdOrderByIdAsc(context.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ProfileResponse create(AutofillContext context, CreateProfileRequest request) {
        if (request.name() == null || request.name().isBlank())
            throw new InvalidResourceStateException("Profile name is required.");

        String name = Normalizer.normalize(
                request.name().strip().replaceAll("(?U)\\s+", " "),
                Normalizer.Form.NFKC
        );

        if (name.isBlank() || name.length() > ProfileConstants.PROFILE_NAME_MAX)
            throw new InvalidResourceStateException("Invalid profile name.");

        String normalizedName = name.toLowerCase(Locale.ROOT);

        if (profileRepository.existsByUser_IdAndNormalizedName(context.userId(), normalizedName))
            throw duplicateName();

        AutofillProfile profile = new AutofillProfile();

        profile.setUser(userRepository.getReferenceById(context.userId()));
        profile.setName(name);
        profile.setNormalizedName(normalizedName);
        profile.setEnabled(false);

        try {
            return toResponse(profileRepository.saveAndFlush(profile));
        } catch (DataIntegrityViolationException exception) {
            // Database uniqueness protects against concurrent duplicate creation.
            log.debug(exception.getMessage(), exception);
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Profile could not be created because of a data conflict.",
                    exception
            );
        }
    }

    private Set<String> normalizeOrigins(ConfigureProfileRequest request) {
        return switch (request.scope()) {
            case GLOBAL -> {
                if (!request.websiteOrigins().isEmpty())
                    throw new InvalidResourceStateException("Global profiles cannot specify websites.");

                yield Set.of();
            }
            case WEBSITE -> {
                if (request.websiteOrigins().isEmpty())
                    throw new InvalidResourceStateException("Website profiles must specify at least one website.");

                yield request
                        .websiteOrigins()
                        .stream()
                        .map(siteOriginNormalizer::normalize)
                        .collect(Collectors.toSet());
            }
        };
    }

    private void validateActivation(Long userId, Long profileId, ProfileScope scope, Set<String> origins) {
        boolean conflicting = switch (scope) {
            case GLOBAL -> profileRepository.existsByUser_IdAndEnabledTrueAndScopeAndIdNot(userId, scope, profileId);
            case WEBSITE -> profileRepository.countConflictingWebsiteProfiles(userId, scope, profileId, origins) > 0;
        };

        if (conflicting)
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another enabled profile already occupies this scope."
            );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileResponse configure(AutofillContext context, Long profileId, ConfigureProfileRequest request) {
        Set<String> origins = normalizeOrigins(request);

        // Serialize configuration changes for this user.
        userRepository.findByIdForUpdate(context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User", context.userId()));

        AutofillProfile profile = profileRepository.findOwnedForUpdate(profileId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Profile", profileId));

        // Disabled profiles do not participate in activation conflicts.
        if (request.enabled())
            validateActivation(context.userId(), profileId, request.scope(), origins);

        profile.setScope(request.scope());
        profile.setEnabled(request.enabled());

        // Update the Hibernate-managed collection.
        profile.getWebsiteOrigins().clear();
        profile.getWebsiteOrigins().addAll(origins);

        return toResponse(profileRepository.saveAndFlush(profile));
    }

    private ResponseStatusException duplicateName() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                "A profile with this name already exists."
        );
    }

    private ProfileResponse toResponse(AutofillProfile profile) {
        return new ProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.isEnabled(),
                profile.getCreatedAt(),
                profile.getUpdatedAt(),
                profile.getScope(),
                Set.copyOf(profile.getWebsiteOrigins())
        );
    }
}
