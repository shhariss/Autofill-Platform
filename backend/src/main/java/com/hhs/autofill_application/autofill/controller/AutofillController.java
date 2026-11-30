package com.hhs.autofill_application.autofill.controller;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.resolve.ResolveRequest;
import com.hhs.autofill_application.autofill.dto.resolve.ResolveResponse;
import com.hhs.autofill_application.autofill.service.AutofillService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/autofill")
@RequiredArgsConstructor
public class AutofillController {
    private final AutofillService autofillService;

    @PostMapping("/resolve")
    public ResolveResponse resolve(
            @Valid
            @RequestBody
            ResolveRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        AutofillContext context = new AutofillContext(Long.valueOf(principal.getName()));
        return autofillService.resolve(context, request);
    }
}
