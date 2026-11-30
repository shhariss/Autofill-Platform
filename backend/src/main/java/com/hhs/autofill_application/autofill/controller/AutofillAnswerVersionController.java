package com.hhs.autofill_application.autofill.controller;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.version.AnswerVersionResponse;
import com.hhs.autofill_application.autofill.dto.version.CreateAnswerVersionRequest;
import com.hhs.autofill_application.autofill.dto.version.SelectAnswerVersionRequest;
import com.hhs.autofill_application.autofill.service.AutofillAnswerVersionService;
import com.hhs.autofill_application.security.principal.AuthenticatedUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/autofill/data/{dataId}/versions")
@RequiredArgsConstructor
public class AutofillAnswerVersionController {
    private final AutofillAnswerVersionService versionService;

    private AutofillContext context(OAuth2AuthenticatedPrincipal principal) {
        return new AutofillContext(AuthenticatedUserId.from(principal));
    }

    @GetMapping
    public List<AnswerVersionResponse> list(
            @PathVariable
            Long dataId,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return versionService.list(context(principal), dataId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnswerVersionResponse create(
            @PathVariable
            Long dataId,

            @Valid
            @RequestBody
            CreateAnswerVersionRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return versionService.create(context(principal), dataId, request);
    }

    @PutMapping("/current")
    public AnswerVersionResponse selectCurrent(
            @PathVariable
            Long dataId,

            @Valid
            @RequestBody
            SelectAnswerVersionRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return versionService.selectCurrent(context(principal), dataId, request.versionId());
    }
}
