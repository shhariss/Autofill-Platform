package com.hhs.autofill_application.autofill.profile.controller;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.profile.dto.ConfigureProfileRequest;
import com.hhs.autofill_application.autofill.profile.dto.CreateProfileRequest;
import com.hhs.autofill_application.autofill.profile.dto.ProfileResponse;
import com.hhs.autofill_application.autofill.profile.service.AutofillProfileManagementService;
import com.hhs.autofill_application.security.principal.AuthenticatedUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/autofill/profiles")
@RequiredArgsConstructor
public class AutofillProfileController {
    private final AutofillProfileManagementService managementService;

    // I'll deal with this duplicate code later
    private AutofillContext context(OAuth2AuthenticatedPrincipal principal) {
        return new AutofillContext(AuthenticatedUserId.from(principal));
    }

    @GetMapping
    public List<ProfileResponse> list(
            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.list(context(principal));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileResponse create(
            @Valid
            @RequestBody
            CreateProfileRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.create(context(principal), request);
    }

    @PutMapping("/{profileId}/configuration")
    public ProfileResponse configure(
            @PathVariable
            Long profileId,

            @Valid
            @RequestBody
            ConfigureProfileRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.configure(context(principal), profileId, request);
    }
}
