package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.resolve.FieldObservationRequest;
import com.hhs.autofill_application.autofill.dto.resolve.FieldOptionRequest;
import com.hhs.autofill_application.autofill.entity.*;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import com.hhs.autofill_application.autofill.enums.MatchMethod;
import com.hhs.autofill_application.autofill.enums.SemanticSelectionState;
import com.hhs.autofill_application.autofill.event.ObservationIndexRequestedEvent;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepository;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepresentationRepository;
import com.hhs.autofill_application.autofill.repository.AutofillDataVersionRepository;
import com.hhs.autofill_application.autofill.repository.FieldObservationRepository;
import com.hhs.autofill_application.autofill.service.dto.*;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import com.hhs.autofill_application.user.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.hhs.autofill_application.autofill.common.VectorConstants.MIN_SCORE_GAP;
import static com.hhs.autofill_application.autofill.common.VectorConstants.MIN_SEMANTIC_SCORE;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutofillMatcher {
    private final FieldObservationRepository fieldObservationRepository;
    private final AutofillDataRepository autofillDataRepository;
    private final AutofillDataVersionRepository versionRepository;
    private final AutofillDataRepresentationRepository representationRepository;
    private final FieldNormalizer fieldNormalizer;
    private final FieldFingerprintService fieldFingerprintService;
    private final RepresentationFingerprintService representationFingerprintService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObservationIndexSnapshotService snapshotService;
    private final AppUserRepository userRepository;

    // We'll annihalate this later to remove hardcoded values
    private static final Set<String> QUESTION_FILLER = Set.of(
            "the", "a", "an", "your", "you", "please", "enter", "provide", "select",
            "choose", "what", "which", "how", "many", "do", "does", "have", "has",
            "should", "would", "could", "can", "may", "will", "we", "us", "like",
            "is", "are", "with", "of", "in", "for", "to", "this", "field"
    );

    private static final Map<String, String> QUESTION_ALIASES = Map.ofEntries(
            Map.entry("given", "first"),
            Map.entry("surname", "last"),
            Map.entry("family", "last"),
            Map.entry("telephone", "phone"),
            Map.entry("preference", "preferred")
    );

    @Transactional
    public Optional<MatchDecision> findExact(AutofillContext context, FieldObservationRequest request) {
        String fingerprint = fieldFingerprintService.fingerprint(request);

        // The same HTML field must produce different lookup keys for different users.
        String scopedFingerprint = fieldFingerprintService.scopedFingerprint(context.userId(), fingerprint);
        Optional<FieldObservation> existing = fieldObservationRepository.findByScopedFingerprint(scopedFingerprint);

        if (existing.isEmpty()) {
            log.debug("No exact match found for current user.");
            return Optional.empty();
        }

        FieldObservation observation = existing.get();
        AutofillData data = observation.getAutofillData();

        // The scoped hash is a lookup mechanism, not our authorization authority.
        // Verify ownership using the persisted relationship.
        if (data == null
                || data.getUser() == null
                || !context.userId().equals(data.getUser().getId())
                || !fingerprint.equals(observation.getObservationFingerprint())
        ) {
            log.debug("No exact match found for current user.");
            throw new InvalidResourceStateException("Invalid observation ownership.");
        }

        refreshSeenObservation(observation, request, fieldNormalizer.normalize(request));

        return Optional.of(
                new MatchDecision(
                        observation,
                        data,
                        MatchMethod.EXACT_FINGERPRINT
                )
        );
    }

    private MatchDecision createNewData(
            AutofillContext context,
            FieldObservationRequest request,
            String fingerprint,
            String normalizedText,
            List<String> initialValues
    ) {
        AutofillData data = new AutofillData();

        data.setUser(userRepository.getReferenceById(context.userId()));
        data.setDisplayName(resolveDisplayName(request));
        data.setEnabled(true);

        data = autofillDataRepository.save(data);

        FieldObservation observation = createObservation(context, request, fingerprint, normalizedText);

        observation.setAutofillData(data);
        data.getObservations().add(observation);

        FieldObservation savedObservation = fieldObservationRepository.save(observation);

        // One historical version is created with the initial learned answer.
        AutofillDataVersion version = new AutofillDataVersion();

        version.setAutofillData(data);
        version.setVersionNumber(1);
        version.setDefaultValue(initialValues.size() == 1 ? initialValues.getFirst() : null);
        version = versionRepository.save(version);

        data.getVersions().add(version);
        data.setCurrentVersion(version);

        createInitialRepresentation(version, savedObservation, request, initialValues);

        // Request vector indexing after the surrounding transaction commits.
        eventPublisher.publishEvent(new ObservationIndexRequestedEvent(savedObservation.getId()));

        log.debug("Initialized new AutofillData and requested observation indexing.");
        return new MatchDecision(savedObservation, data, MatchMethod.NEW_DATA);
    }

    private FieldObservation createObservation(
            AutofillContext context,
            FieldObservationRequest request,
            String fingerprint,
            String normalizedText
    ) {
        FieldObservation observation = new FieldObservation();

        observation.setPageOrigin(request.pageOrigin());
        observation.setPageTitle(request.pageTitle());
        observation.setFieldContext(request.fieldContext());
        observation.setLabel(request.label());
        observation.setAriaLabel(request.ariaLabel());
        observation.setPlaceholder(request.placeholder());
        observation.setFieldName(request.fieldName());
        observation.setHtmlId(request.htmlId());
        observation.setInputType(request.inputType());
        observation.setAutocomplete(request.autocomplete());
        observation.setControlType(request.controlType());
        observation.setRequired(request.required());
        observation.setMultiple(request.multiple());
        observation.setReadOnly(request.readOnly());
        observation.setDisabled(request.disabled());
        observation.setMin(request.min());
        observation.setMax(request.max());
        observation.setStep(request.step());
        observation.setPattern(request.pattern());
        observation.setNormalizedText(normalizedText);
        observation.setObservationFingerprint(fingerprint);
        observation.setScopedFingerprint(fieldFingerprintService.scopedFingerprint(context.userId(), fingerprint));
        observation.setLastSeenAt(Instant.now());

        List<FieldOptionRequest> options = request.options() == null ? List.of() : request.options();

        for (FieldOptionRequest optionRequest : options) {
            FieldOption option = new FieldOption();
            option.setFieldObservation(observation);
            option.setPosition(optionRequest.position());
            option.setLabel(optionRequest.label());
            option.setSubmittedValue(optionRequest.submittedValue());
            option.setDisabled(optionRequest.disabled());
            option.setPlaceholder(optionRequest.placeholder());

            observation.getOptions().add(option);
        }

        return observation;
    }

    private void refreshSeenObservation(
            FieldObservation observation,
            FieldObservationRequest request,
            String normalizedText
    ) {
        observation.setLastSeenAt(Instant.now());
        observation.setSeenCount(Math.max(1, observation.getSeenCount()) + 1);
        observation.setPageTitle(request.pageTitle());
        observation.setNormalizedText(normalizedText);
        observation.setDisabled(request.disabled());

        if (request.options() != null) {
            Map<Integer, FieldOptionRequest> incomingOptions = new HashMap<>();

            for (FieldOptionRequest option : request.options())
                incomingOptions.put(option.position(), option);

            for (FieldOption option : observation.getOptions()) {
                FieldOptionRequest incoming = incomingOptions.get(option.getPosition());

                if (incoming != null)
                    option.setDisabled(incoming.disabled());
            }
        }
    }

    private void createInitialRepresentation(
            AutofillDataVersion version,
            FieldObservation observation,
            FieldObservationRequest request,
            List<String> values
    ) {
        String optionSetFingerprint = fieldFingerprintService.optionSetFingerprint(request.options());
        AutofillDataRepresentation representation = new AutofillDataRepresentation();

        representation.setVersion(version);
        representation.setSourceObservation(observation);
        representation.setControlType(request.controlType());
        representation.setOptionSetFingerprint(optionSetFingerprint);
        representation.setResponseValues(new ArrayList<>(values));
        representation.setRepresentationFingerprint(
                representationFingerprintService.fingerprint(
                        version.getId(),
                        request.controlType(),
                        optionSetFingerprint,
                        values
                )
        );

        version.getRepresentations().add(representation);
        representationRepository.save(representation);
    }

    private List<String> getInitialValues(FieldObservationRequest request) {
        if (request.currentValues() == null || request.currentValues().isEmpty())
            return List.of();

        if (request.controlType() == FieldControlType.CHECKBOX) {
            // For a single checkbox, [] means "not learned", not "false".
            // Explicit ["false"] is a valid saved answer; the extension must send it only when the user deliberately chose that state.
            if (request.currentValues().size() != 1)
                return List.of();

            Optional<Boolean> state = fieldNormalizer.booleanValue(request.currentValues().getFirst());

            if (state.isEmpty() || (request.required() && !state.get()))
                return List.of();

            return List.of(state.get().toString());
        }

        Set<String> unavailableValues = request.options() == null ? Set.of()
                : request.options().stream()
                .filter(option -> !fieldNormalizer.isAvailable(option))
                .map(FieldOptionRequest::submittedValue)
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.toSet());

        Set<String> usableValues = new LinkedHashSet<>();

        for (String value : request.currentValues())
            if (value != null && !value.isBlank() && !unavailableValues.contains(value))
                usableValues.add(value);

        return List.copyOf(usableValues);
    }

    private String resolveDisplayName(FieldObservationRequest request) {
        String displayName = firstNonBlank(
                request.label(),
                request.ariaLabel(),
                request.placeholder(),
                request.fieldName(),
                request.fieldContext()
        );

        if (displayName == null)
            return "Unlabeled field";

        displayName = displayName.strip();

        return displayName.length() > AutofillLimits.DISPLAY_NAME_MAX
                ? displayName.substring(0, AutofillLimits.DISPLAY_NAME_MAX)
                : displayName;
    }

    private String firstNonBlank(String... values) {
        for (String value : values)
            if (value != null && !value.isBlank())
                return value;
        return null;
    }

    @Transactional(readOnly = true)
    public SemanticSelection selectSemanticCandidate(
            AutofillContext context,
            FieldObservationRequest request,
            List<SemanticCandidate> candidates
    ) {
        List<ScoredMatch> matches = new ArrayList<>();

        for (SemanticCandidate candidate : candidates) {
            log.debug(
                    "Semantic candidate: observationId={}, score={}, minimum={}",
                    candidate.observationId(),
                    candidate.score(),
                    MIN_SEMANTIC_SCORE
            );

            if (candidate.score() < MIN_SEMANTIC_SCORE)
                continue;

            // A vector is a search hint. Recheck its associated database record.
            Optional<IndexableObservation> snapshot = snapshotService.loadEligible(candidate.observationId());

            if (snapshot.isEmpty() || !snapshot.get().autofillDataId().equals(candidate.autofillDataId()))
                continue;

            Optional<FieldObservation> stored = fieldObservationRepository.findById(candidate.observationId());

            if (stored.isEmpty())
                continue;

            AutofillData data = stored.get().getAutofillData();

            // An embedding result is never trusted as proof of ownership.
            if (data == null
                    || data.getUser() == null
                    || !context.userId().equals(data.getUser().getId())
            ) {
                continue;
            }

            if (!sameFieldMeaning(stored.get(), request))
                continue;

            matches.add(
                    new ScoredMatch(
                            new MatchDecision(
                                    stored.get(),
                                    stored.get().getAutofillData(),
                                    MatchMethod.SEMANTIC
                            ),
                            candidate.score()
                    )
            );
        }

        matches.sort(Comparator.comparingDouble(ScoredMatch::score).reversed());

        if (matches.isEmpty())
            return new SemanticSelection(SemanticSelectionState.NONE, null);

        // Multiple distinct answer concepts for the same question are ambiguous.
        // Never select a user's value solely because its vector scored higher.
        if (matches.size() > 1) {
            double gap = matches.getFirst().score() - matches.get(1).score();

            log.debug(
                    "Multiple answer concepts fit one question; gap={}, belowRecommendedGap={}",
                    gap,
                    gap < MIN_SCORE_GAP
            );

            return new SemanticSelection(SemanticSelectionState.AMBIGUOUS, null);
        }

        log.debug(
                "Selected semantic observation {} with score {}.",
                matches.getFirst().decision().observation().getId(),
                matches.getFirst().score()
        );

        return new SemanticSelection(SemanticSelectionState.SELECTED, matches.getFirst().decision());
    }

    @Transactional
    public void linkSemantic(
            AutofillContext context,
            FieldObservationRequest request,
            MatchDecision selected
    ) {
        if (selected.method() != MatchMethod.SEMANTIC) {
            log.debug("Attempted to link a non-semantic match decision: {}", selected.method());
            throw new InvalidResourceStateException("Expected a semantic decision.");
        }

        AutofillData data = selected.autofillData();

        // Never link an inferred observation to another user's data.
        if (!context.userId().equals(data.getUser().getId())) {
            log.debug("Attempted to link a non-user match decision: {}", context.userId());
            throw new InvalidResourceStateException("Invalid semantic match ownership.");
        }

        FieldObservation alias = createObservation(
                context,
                request,
                fieldFingerprintService.fingerprint(request),
                fieldNormalizer.normalize(request)
        );

        alias.setAutofillData(data);
        data.getObservations().add(alias);

        FieldObservation saved = fieldObservationRepository.save(alias);

        // Do NOT index automatically inferred aliases.
        // A mistaken inference must not become training/search evidence for another future match.
        log.debug("Linked semantic alias {} to data {} without indexing.", saved.getId(), data.getId());
    }

    public boolean hasInitialValues(FieldObservationRequest request) {
        return !getInitialValues(request).isEmpty();
    }

    public boolean currentValuesAgree(
            FieldObservationRequest request,
            List<String> resolvedValues
    ) {
        List<String> currentValues = getInitialValues(request);

        if (currentValues.isEmpty())
            return true;

        // Compare submitted values, not visible labels: the resolver has already converted the saved answer into the target's value format.
        Set<String> expected = resolvedValues.stream().map(fieldNormalizer::normalizeText).collect(Collectors.toSet());
        Set<String> actual = currentValues.stream().map(fieldNormalizer::normalizeText).collect(Collectors.toSet());

        return actual.equals(expected);
    }

    // Vector similarity proposes candidates; it never proves two questions are identical.
    // Require canonical question terms to agree.
    // This deliberately rejects an unqualified "Name" as equivalent to either "First Name" or "Last Name".
    private boolean sameFieldMeaning(FieldObservation stored, FieldObservationRequest incoming) {
        Set<String> storedTerms = questionTerms(fieldNormalizer.semanticQuestion(stored));
        Set<String> incomingTerms = questionTerms(fieldNormalizer.semanticQuestion(incoming));

        boolean sameMeaning = !storedTerms.isEmpty() && storedTerms.equals(incomingTerms);

        if (!sameMeaning)
            log.debug(
                    "Rejected semantic identity for observation {} and client field {}.",
                    stored.getId(),
                    incoming.clientFieldId()
            );

        return sameMeaning;
    }

    private Set<String> questionTerms(String question) {
        // Convert camelCase and e-mail so equivalent labels tokenize the same way.
        String readable = question
                .replaceAll("(?i)e[-\\s]?mail", "email")
                .replaceAll("([a-z])([A-Z])", "$1 $2");

        return Arrays.stream(readable.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(token -> !token.isBlank() && !QUESTION_FILLER.contains(token))
                .map(token -> QUESTION_ALIASES.getOrDefault(token, token))
                .collect(Collectors.toSet());
    }

    @Transactional
    public Optional<MatchDecision> initializeWithoutExactLookup(
            AutofillContext context,
            FieldObservationRequest request
    ) {
        // Called only after the final transaction rechecked the exact fingerprint.
        List<String> initialValues = getInitialValues(request);

        if (initialValues.isEmpty())
            return Optional.empty();

        return Optional.of(
                createNewData(
                        context,
                        request,
                        fieldFingerprintService.fingerprint(request),
                        fieldNormalizer.normalize(request),
                        initialValues
                )
        );
    }
}
