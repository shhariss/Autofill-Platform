package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.common.SiteOriginNormalizer;
import com.hhs.autofill_application.autofill.common.VectorConstants;
import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.resolve.FieldObservationRequest;
import com.hhs.autofill_application.autofill.dto.resolve.ResolveRequest;
import com.hhs.autofill_application.autofill.dto.resolve.ResolveResponse;
import com.hhs.autofill_application.autofill.dto.resolve.ResolvedField;
import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.entity.AutofillDataVersion;
import com.hhs.autofill_application.autofill.enums.ResolveStatus;
import com.hhs.autofill_application.autofill.enums.SemanticSelectionState;
import com.hhs.autofill_application.autofill.policy.entity.FieldPolicyRule;
import com.hhs.autofill_application.autofill.policy.service.FieldPolicyService;
import com.hhs.autofill_application.autofill.profile.dto.ProfileAnswerSelection;
import com.hhs.autofill_application.autofill.profile.service.ProfileSelectionService;
import com.hhs.autofill_application.autofill.repository.AutofillDataVersionRepository;
import com.hhs.autofill_application.autofill.service.dto.MatchDecision;
import com.hhs.autofill_application.autofill.service.dto.SemanticCandidate;
import com.hhs.autofill_application.autofill.service.dto.SemanticSelection;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutofillService {
    private final AutofillMatcher autofillMatcher;
    private final AutofillResponseResolver autofillResponseResolver;
    private final FieldNormalizer fieldNormalizer;
    private final ObjectProvider<SemanticSearchService> semanticSearchProvider;
    private final PlatformTransactionManager transactionManager;
    private final FieldPolicyService fieldPolicyService;
    private final ProfileSelectionService profileSelectionService;
    private final AutofillDataVersionRepository versionRepository;
    private final SiteOriginNormalizer siteOriginNormalizer;

    private final AtomicLong semanticUnavailableUntil = new AtomicLong(0);

    public ResolveResponse resolve(AutofillContext context, ResolveRequest request) {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);

        /// If size contains an overflow, it is contained by {@link List#size()}
        /// or {@link AutofillLimits#FIELDS_PER_BATCH_MAX}
        List<ResolvedField> resolvedFields = new ArrayList<>(request.fields().size());

        // Load the user's rules once for the entire batch.
        List<FieldPolicyRule> rules = fieldPolicyService.loadEnabledRules(context);

        Map<String, Map<Long, ProfileAnswerSelection>> profilesByOrigin = new HashMap<>();

        for (FieldObservationRequest field : request.fields()) {
            if (fieldPolicyService.isBlocked(rules, field)) {
                resolvedFields.add(blocked(field));
                continue;
            }

            resolvedFields.add(resolveField(context, field, transactionTemplate, profilesByOrigin));
        }

        log.debug("Processed autofill batch containing {} fields.", resolvedFields.size());
        return new ResolveResponse(List.copyOf(resolvedFields));
    }


    private ResolvedField resolveField(
            AutofillContext context,
            FieldObservationRequest field,
            TransactionTemplate transactionTemplate,
            Map<String, Map<Long, ProfileAnswerSelection>> profilesByOrigin
    ) {
        // One technical eligibility check. Empty user answers are valid.
        if (!fieldNormalizer.isMatchable(field))
            return noMatch(field);

        String origin = siteOriginNormalizer.normalize(field.pageOrigin());

        // Load profile selections only once per normalized website origin.
        Map<Long, ProfileAnswerSelection> selections = profilesByOrigin.computeIfAbsent(
                origin,
                key -> profileSelectionService.load(context, key)
        );

        // Transaction 1: exact matching returns immediately; no embedding request.
        Optional<ResolvedField> exactResult = transactionTemplate.execute(
                status -> autofillMatcher.findExact(context, field)
                        .map(match -> resolveWithProfile(match, field, selections))
        );

        if (exactResult != null && exactResult.isPresent())
            return exactResult.get();

        // Ollama and pgvector run outside the database transaction.
        List<SemanticCandidate> candidates = searchSemantically(context, field);

        // Transaction 2: verify identity, preview conversion, then save only if safe.
        ResolvedField result = transactionTemplate.execute(status -> {
            // The field might have been initialized by a concurrent request.
            Optional<MatchDecision> exact = autofillMatcher.findExact(context, field);

            if (exact.isPresent())
                return resolveWithProfile(exact.get(), field, selections);

            SemanticSelection selection = autofillMatcher.selectSemanticCandidate(context, field, candidates);

            if (selection.state() == SemanticSelectionState.AMBIGUOUS) {
                // Don't make duplicate answer concepts while identity is unresolved.
                return autofillMatcher.hasInitialValues(field) ? noSafeValue(field, null) : noMatch(field);
            }

            if (selection.state() == SemanticSelectionState.SELECTED) {
                MatchDecision candidate = selection.match();
                ResolvedField preview = resolveWithProfile(candidate, field, selections);

                // An identity match is not automatically a usable answer.
                if (preview.status() != ResolveStatus.INFERRED || preview.responseValues().isEmpty())
                    return preview;

                if (!autofillMatcher.currentValuesAgree(field, preview.responseValues())) {
                    log.debug("Incoming field values conflict with existing data ID {}.", preview.autofillDataId());
                    return noSafeValue(field, preview);
                }

                if (autofillResponseResolver.needsMultiChoiceReview(preview, field)) {
                    // Values can be proposed, but not trusted as a complete answer.
                    return suggested(preview);
                }

                // Only now is it safe to persist the new fingerprint as an alias.
                autofillMatcher.linkSemantic(context, field, candidate);
                return preview;
            }

            // No existing concept qualified. Keep the original initialization behavior.
            return autofillMatcher.initializeWithoutExactLookup(context, field)
                    .map(match -> autofillResponseResolver.resolve(match, field))
                    .orElseGet(() -> noMatch(field));
        });

        return Objects.requireNonNull(result, "Autofill transaction returned null.");
    }

    private List<SemanticCandidate> searchSemantically(AutofillContext context, FieldObservationRequest field) {
        if (System.currentTimeMillis() < semanticUnavailableUntil.get())
            return List.of();

        try {
            SemanticSearchService service = semanticSearchProvider.getIfAvailable();

            if (service == null) {
                log.debug("Semantic search service is not available. Skipping Ollama/pgvector search.");
                return List.of();
            }

            List<SemanticCandidate> candidates = service.findCandidates(context, fieldNormalizer.normalize(field));

            if (semanticUnavailableUntil.getAndSet(0) > 0)
                log.info("Semantic search is available again.");

            return candidates;
        } catch (RuntimeException exception) {
            semanticUnavailableUntil.set(System.currentTimeMillis() + VectorConstants.SEMANTIC_RETRY_DELAY_MS);

            log.warn(
                    "Semantic search failed. Skipping Ollama/pgvector search for {} seconds.",
                    VectorConstants.SEMANTIC_RETRY_DELAY_MS / 1000,
                    exception
            );

            return List.of();
        }
    }

    private ResolvedField resolveWithProfile(
            MatchDecision decision,
            FieldObservationRequest field,
            Map<Long, ProfileAnswerSelection> selections
    ) {
        AutofillData data = decision.autofillData();
        ProfileAnswerSelection selection = selections.get(data.getId());

        // No explicit profile entry: use the current global answer.
        if (selection == null)
            return autofillResponseResolver.resolve(decision, field);

        // An explicitly disabled entry must not fall back to global data.
        if (!selection.enabled())
            return new ResolvedField(
                    field.clientFieldId(),
                    ResolveStatus.DISABLED,
                    data.getId(),
                    null,
                    data.getDisplayName(),
                    List.of()
            );

        AutofillDataVersion version = versionRepository
                .findByIdAndAutofillData_Id(selection.versionId(), data.getId())
                .orElseThrow(() -> new InvalidResourceStateException("Invalid profile answer version."));

        // Reuse the existing version-aware representation resolver.
        return autofillResponseResolver.resolve(decision, field, version);
    }

    private ResolvedField noSafeValue(FieldObservationRequest field, ResolvedField preview) {
        return new ResolvedField(
                field.clientFieldId(), ResolveStatus.NO_SAFE_VALUE,
                preview == null ? null : preview.autofillDataId(), null,
                preview == null ? null : preview.displayName(), List.of()
        );
    }

    private ResolvedField suggested(ResolvedField preview) {
        // The extension must not automatically fill SUGGESTED statuses.
        return new ResolvedField(
                preview.clientFieldId(), ResolveStatus.SUGGESTED,
                preview.autofillDataId(), preview.representationId(),
                preview.displayName(), preview.responseValues()
        );
    }

    private ResolvedField noMatch(FieldObservationRequest request) {
        return new ResolvedField(
                request.clientFieldId(),
                ResolveStatus.NO_MATCH,
                null,
                null,
                null,
                List.of()
        );
    }

    private ResolvedField blocked(FieldObservationRequest field) {
        return new ResolvedField(
                field.clientFieldId(),
                ResolveStatus.BLOCKED,
                null,
                null,
                null,
                List.of()
        );
    }
}
