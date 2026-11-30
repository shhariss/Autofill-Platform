package com.hhs.autofill_application.autofill.policy.controller;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.policy.dto.PolicyRuleEnabledRequest;
import com.hhs.autofill_application.autofill.policy.dto.PolicyRuleResponse;
import com.hhs.autofill_application.autofill.policy.dto.PolicyRuleUpsertRequest;
import com.hhs.autofill_application.autofill.policy.enums.PolicyPack;
import com.hhs.autofill_application.autofill.policy.service.FieldPolicyManagementService;
import com.hhs.autofill_application.security.principal.AuthenticatedUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/autofill/policies")
@RequiredArgsConstructor
public class FieldPolicyController {
    private final FieldPolicyManagementService managementService;

    private AutofillContext context(OAuth2AuthenticatedPrincipal principal) {
        return new AutofillContext(AuthenticatedUserId.from(principal));
    }

    @GetMapping
    public List<PolicyRuleResponse> list(
            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.list(context(principal));
    }

    @GetMapping("/{id}")
    public PolicyRuleResponse get(
            @PathVariable
            Long id,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.get(context(principal), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PolicyRuleResponse create(
            @Valid
            @RequestBody
            PolicyRuleUpsertRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.create(context(principal), request);
    }

    @PutMapping("/{id}")
    public PolicyRuleResponse update(
            @PathVariable
            Long id,

            @Valid @RequestBody
            PolicyRuleUpsertRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.update(context(principal), id, request);
    }

    @PatchMapping("/{id}/enabled")
    public PolicyRuleResponse setEnabled(
            @PathVariable
            Long id,

            @Valid @RequestBody
            PolicyRuleEnabledRequest request,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.setEnabled(context(principal), id, request.enabled());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable
            Long id,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        managementService.delete(context(principal), id);
    }

    @PostMapping("/packs/{pack}/install")
    public List<PolicyRuleResponse> installPack(
            @PathVariable
            PolicyPack pack,

            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        return managementService.installPack(context(principal), pack);
    }
}
