package com.hhs.autofill_application.autofill.controller;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.data.AutofillDataResponse;
import com.hhs.autofill_application.autofill.dto.data.SetAutofillDataEnabledRequest;
import com.hhs.autofill_application.autofill.service.AutofillDataManagementService;
import com.hhs.autofill_application.security.principal.AuthenticatedUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/autofill/data")
@RequiredArgsConstructor
public class AutofillDataController {
    private final AutofillDataManagementService service;

    private AutofillContext context(OAuth2AuthenticatedPrincipal principal) {
        return new AutofillContext(AuthenticatedUserId.from(principal));
    }

    @GetMapping
    public List<AutofillDataResponse> findAll(
            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return service.findAll(context(principal));
    }

    @PatchMapping("/{dataId}/enabled")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setEnabled(
            @PathVariable
            Long dataId,

            @Valid
            @RequestBody
            SetAutofillDataEnabledRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        service.setEnabled(context(principal), dataId, request.enabled());
    }
}
