package com.hhs.autofill_application.autofill.profile.service;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.profile.dto.ProfileAnswerSelection;
import com.hhs.autofill_application.autofill.profile.entity.AutofillProfile;
import com.hhs.autofill_application.autofill.profile.enums.ProfileScope;
import com.hhs.autofill_application.autofill.profile.repository.AutofillProfileEntryRepository;
import com.hhs.autofill_application.autofill.profile.repository.AutofillProfileRepository;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProfileSelectionService {
    private final AutofillProfileRepository profileRepository;
    private final AutofillProfileEntryRepository entryRepository;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<Long, ProfileAnswerSelection> load(AutofillContext context, String pageOrigin) {
        List<AutofillProfile> candidates = profileRepository
                .findEligibleProfiles(
                        context.userId(),
                        pageOrigin,
                        ProfileScope.GLOBAL,
                        ProfileScope.WEBSITE
                );

        if (candidates.isEmpty())
            return Map.of();

        // Website-specific profiles take precedence.
        List<AutofillProfile> preferred = candidates.stream()
                .filter(profile -> profile.getScope() == ProfileScope.WEBSITE)
                .toList();

        // If no website profile exists, consider the global profile.
        if (preferred.isEmpty())
            preferred = candidates;

        // Never choose arbitrarily if the database contains conflicting profiles.
        if (preferred.size() != 1)
            throw new InvalidResourceStateException("Conflicting enabled profiles.");

        AutofillProfile selected = preferred.getFirst();

        return entryRepository
                .findAnswerSelections(selected.getId(), context.userId())
                .stream()
                .collect(Collectors.toUnmodifiableMap(
                        ProfileAnswerSelection::autofillDataId,
                        Function.identity()
                ));
    }
}
