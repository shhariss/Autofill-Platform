package com.hhs.autofill_application.autofill.profile.service;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.entity.AutofillDataVersion;
import com.hhs.autofill_application.autofill.profile.dto.ProfileEntryResponse;
import com.hhs.autofill_application.autofill.profile.dto.SaveProfileEntryRequest;
import com.hhs.autofill_application.autofill.profile.entity.AutofillProfile;
import com.hhs.autofill_application.autofill.profile.entity.AutofillProfileEntry;
import com.hhs.autofill_application.autofill.profile.repository.AutofillProfileEntryRepository;
import com.hhs.autofill_application.autofill.profile.repository.AutofillProfileRepository;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepository;
import com.hhs.autofill_application.autofill.repository.AutofillDataVersionRepository;
import com.hhs.autofill_application.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AutofillProfileEntryService {
    private final AutofillProfileRepository profileRepository;
    private final AutofillProfileEntryRepository entryRepository;
    private final AutofillDataRepository dataRepository;
    private final AutofillDataVersionRepository versionRepository;

    @Transactional(readOnly = true)
    public List<ProfileEntryResponse> list(AutofillContext context, Long profileId) {
        profileRepository.findByIdAndUser_Id(profileId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Profile", profileId));

        return entryRepository
                .findByProfile_IdOrderByAutofillData_IdAsc(profileId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ProfileEntryResponse save(
            AutofillContext context,
            Long profileId,
            Long dataId,
            SaveProfileEntryRequest request
    ) {
        AutofillProfile profile = lockOwnedProfile(context, profileId);

        // Verify that the user owns the referenced field.
        AutofillData data = dataRepository.findByIdAndUser_Id(dataId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Autofill data", dataId));

        // The selected version must belong to that exact field.
        AutofillDataVersion version = versionRepository
                .findByIdAndAutofillData_Id(request.versionId(), dataId)
                .orElseThrow(() -> new ResourceNotFoundException("Answer version", request.versionId()));

        // Reuse an existing entry rather than creating a duplicate.
        AutofillProfileEntry entry = entryRepository.findByProfile_IdAndAutofillData_Id(profileId, dataId)
                .orElseGet(() -> {
                    AutofillProfileEntry created = new AutofillProfileEntry();

                    created.setProfile(profile);
                    created.setAutofillData(data);

                    return created;
                });

        entry.setVersion(version);
        entry.setEnabled(request.enabled());

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional
    public void remove(AutofillContext context, Long profileId, Long dataId) {
        lockOwnedProfile(context, profileId);

        AutofillProfileEntry entry = entryRepository.findByProfile_IdAndAutofillData_Id(profileId, dataId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile entry", dataId));

        // Remove the association, not the underlying saved answer.
        entryRepository.delete(entry);
    }

    private AutofillProfile lockOwnedProfile(AutofillContext context, Long profileId) {
        return profileRepository.findOwnedForUpdate(profileId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Profile", profileId));
    }

    private ProfileEntryResponse toResponse(AutofillProfileEntry entry) {
        AutofillDataVersion version = entry.getVersion();

        return new ProfileEntryResponse(
                entry.getId(),
                entry.getAutofillData().getId(),
                version.getId(),
                version.getVersionNumber(),
                version.getDefaultValue(),
                entry.isEnabled()
        );
    }
}
