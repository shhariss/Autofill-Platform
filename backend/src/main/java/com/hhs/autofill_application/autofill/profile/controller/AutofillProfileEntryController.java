package com.hhs.autofill_application.autofill.profile.controller;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.profile.dto.ProfileEntryResponse;
import com.hhs.autofill_application.autofill.profile.dto.SaveProfileEntryRequest;
import com.hhs.autofill_application.autofill.profile.service.AutofillProfileEntryService;
import com.hhs.autofill_application.security.principal.AuthenticatedUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/autofill/profiles/{profileId}/entries")
@RequiredArgsConstructor
public class AutofillProfileEntryController {
    private final AutofillProfileEntryService entryService;

    private AutofillContext context(OAuth2AuthenticatedPrincipal principal) {
        return new AutofillContext(AuthenticatedUserId.from(principal));
    }

    @GetMapping
    public List<ProfileEntryResponse> list(
            @PathVariable
            Long profileId,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return entryService.list(context(principal), profileId);
    }

    @PutMapping("/{dataId}")
    public ProfileEntryResponse save(
            @PathVariable
            Long profileId,

            @PathVariable
            Long dataId,

            @Valid @RequestBody
            SaveProfileEntryRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return entryService.save(context(principal), profileId, dataId, request);
    }

    @DeleteMapping("/{dataId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @PathVariable
            Long profileId,

            @PathVariable
            Long dataId,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        entryService.remove(context(principal), profileId, dataId);
    }
}
