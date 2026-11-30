package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.resolve.FieldObservationRequest;
import com.hhs.autofill_application.autofill.dto.resolve.FieldOptionRequest;
import com.hhs.autofill_application.autofill.dto.resolve.ResolvedField;
import com.hhs.autofill_application.autofill.entity.*;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import com.hhs.autofill_application.autofill.enums.ResolveStatus;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepresentationRepository;
import com.hhs.autofill_application.autofill.service.dto.MatchDecision;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import com.hhs.autofill_application.common.util.InternalOnly;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

// This file contains logic for resolving the appropriate response values for a given field observation request,
// based on the matched AutofillData and its representations. It handles various scenarios, including disabled fields,
// read-only fields, multiple matching representations, and deriving safe values from default values when applicable.
@Service
@RequiredArgsConstructor
@Slf4j
@InternalOnly
public class AutofillResponseResolver {
    private final AutofillDataRepresentationRepository representationRepository;
    private final FieldFingerprintService fieldFingerprintService;
    private final FieldNormalizer fieldNormalizer;

    @Transactional(readOnly = true)
    public ResolvedField resolve(MatchDecision decision, FieldObservationRequest request) {
        return resolve(decision, request, decision.autofillData().getCurrentVersion());
    }

    // Profiles will pass a pinned version here instead of the global current version.
    @Transactional(readOnly = true)
    public ResolvedField resolve(
            MatchDecision decision,
            FieldObservationRequest request,
            AutofillDataVersion version
    ) {
        AutofillData data = decision.autofillData();

        if (version == null)
            return result(request, data, ResolveStatus.NO_SAFE_VALUE, null, List.of());

        // Never use an answer version from another logical field.
        if (version.getAutofillData() == null
                || !Objects.equals(version.getAutofillData().getId(), data.getId())) {
            throw new InvalidResourceStateException("Answer version does not belong to this field.");
        }

        if (!data.isEnabled())
            return result(request, data, ResolveStatus.DISABLED, null, List.of());

        if (request.disabled() || request.readOnly())
            return result(request, data, ResolveStatus.NO_SAFE_VALUE, null, List.of());

        String optionSetFingerprint = fieldFingerprintService.optionSetFingerprint(request.options());

        List<AutofillDataRepresentation> representations =
                representationRepository.findByVersion_IdAndControlType(version.getId(), request.controlType())
                        .stream()
                        .filter(representation -> Objects.equals(
                                representation.getOptionSetFingerprint(),
                                optionSetFingerprint
                        ))
                        .toList();

        // If multiple representations match the same AutofillData ID and control type, we cannot safely select one,
        // so we log a warning and return NO_SAFE_VALUE.
        if (representations.size() > 1) {
            log.warn(
                    "Multiple representations match AutofillData ID {} and control type {}. Refusing to select one.",
                    data.getId(),
                    request.controlType()
            );

            return result(request, data, ResolveStatus.NO_SAFE_VALUE, null, List.of());
        }

        if (representations.size() == 1) {
            AutofillDataRepresentation representation = representations.getFirst();

            if (isValidRepresentation(representation, request)) {
                return result(
                        request,
                        data,
                        successStatus(decision),
                        representation.getId(),
                        representation.getResponseValues()
                );
            }

            log.warn(
                    "A stored representation for AutofillData ID {} is incompatible with the current field.",
                    data.getId()
            );
        }

        // Direct representation matching has already failed.
        // Try converting a saved representation to the incoming field's format.
        Optional<ResolvedField> converted = resolveCrossControl(decision, version, request);

        return converted.orElseGet(() ->
                // Else: No representation or conversion produced a safe answer.
                // Do not fall back to an unvalidated default value.
                result(request, data, ResolveStatus.NO_SAFE_VALUE, null, List.of())
        );
    }

    private ResolveStatus successStatus(MatchDecision decision) {
        return switch (decision.method()) {
            case EXACT_FINGERPRINT -> ResolveStatus.MATCHED;
            case NEW_DATA -> ResolveStatus.INITIALIZED;
            case SEMANTIC -> ResolveStatus.INFERRED;
        };
    }

    private boolean isValidRepresentation(AutofillDataRepresentation representation, FieldObservationRequest request) {
        List<String> values = representation.getResponseValues();

        if (values == null || values.isEmpty()
                || values.stream().anyMatch(value -> value == null || value.isBlank())
        ) {
            return false;
        }

        return switch (request.controlType()) {
            // Direct representation matching must validate the actual target format, not just the number of
            // saved values.
            case TEXT, TEXTAREA, NUMBER, DATE, DATETIME, EMAIL, URL ->
                    values.size() == 1 && isValidScalar(values.getFirst(), request);
            case SELECT, RADIO_GROUP, CHECKBOX_GROUP, CUSTOM ->
                    (request.multiple() || values.size() == 1)
                            && valuesMatchAvailableOptions(values, request.options());
            // A binary checkbox stores an explicit checked/unchecked state.
            case CHECKBOX -> values.size() == 1
                    && fieldNormalizer.booleanValue(values.getFirst())
                    .filter(checked -> checked || !request.required()).isPresent();
            case PASSWORD -> values.size() == 1 && isValidScalar(values.getFirst(), request);
            case UNKNOWN -> false;
        };
    }

    // Reuse the same format/option validation when a user edits a saved answer.
    // The incoming request is reconstructed from the trusted saved observation, not from client-supplied
    // control metadata.
    public boolean isValidEditedAnswer(
            AutofillDataRepresentation source,
            List<String> proposedValues
    ) {
        if (source == null
                || source.getSourceObservation() == null
                || proposedValues == null
                || source.getControlType() == null
        ) {
            return false;
        }

        FieldObservation observation = source.getSourceObservation();

        if (observation.getControlType() != source.getControlType())
            return false;

        List<FieldOptionRequest> options = observation.getOptions().stream()
                .map(option -> new FieldOptionRequest(
                        option.getPosition(), option.getLabel(), option.getSubmittedValue(),
                        option.isDisabled(), option.isPlaceholder()
                ))
                .toList();

        FieldObservationRequest savedTarget = new FieldObservationRequest(
                "saved-answer", observation.getPageOrigin(),
                observation.getPageTitle(), observation.getFieldContext(),
                observation.getLabel(), observation.getAriaLabel(), observation.getPlaceholder(),
                observation.getFieldName(), observation.getHtmlId(), observation.getInputType(),
                observation.getAutocomplete(), observation.getControlType(),
                observation.isRequired(), observation.isMultiple(),
                false, false,
                observation.getMin(), observation.getMax(), observation.getStep(),
                observation.getPattern(), options, proposedValues
        );

        AutofillDataRepresentation candidate = new AutofillDataRepresentation();

        candidate.setResponseValues(proposedValues);
        return isValidRepresentation(candidate, savedTarget);
    }

    private boolean valuesMatchAvailableOptions(List<String> values, List<FieldOptionRequest> options) {
        if (options == null || options.isEmpty())
            return false;

        Set<String> availableValues = options.stream()
                .filter(fieldNormalizer::isAvailable)
                .map(FieldOptionRequest::submittedValue)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return availableValues.containsAll(values);
    }

    private Optional<ResolvedField> resolveCrossControl(
            MatchDecision decision,
            AutofillDataVersion version,
            FieldObservationRequest request
    ) {
        AutofillData data = decision.autofillData();
        List<ConvertedAnswer> answers = new ArrayList<>();

        for (AutofillDataRepresentation representation : version.getRepresentations()) {
            List<String> values = representation.getResponseValues();

            if (values == null
                    || values.isEmpty()
                    || values.stream().noneMatch(value -> value != null && !value.isBlank())
            ) {
                continue;
            }


            convertValues(values, representation, request)
                    .ifPresent(converted ->
                            answers.add(new ConvertedAnswer(representation.getId(), converted)));
        }

        // Development data always has an authoritative representation.
        // Do not infer from defaultValue: it might be a code without a known label.
        if (answers.isEmpty()) {
            log.debug(
                    "No valid answers could be derived for AutofillData ID {} and client field {}.",
                    data.getId(),
                    request.clientFieldId()
            );
            return Optional.empty();
        }

        ConvertedAnswer best = answers.getFirst();

        // Multi-choice answers are sets: order is irrelevant, duplicates are not.
        // Build the reference set once instead of rebuilding it per representation.
        Set<String> expected = new HashSet<>(best.values());
        boolean conflicting = expected.size() != best.values().size()
                || answers.stream().anyMatch(answer ->
                answer.values().size() != best.values().size() || !new HashSet<>(answer.values()).equals(expected));

        if (conflicting) {
            log.debug(
                    "Conflicting answers derived for AutofillData ID {} and client field {}. Refusing to select one.",
                    data.getId(),
                    request.clientFieldId()
            );
            return Optional.empty();
        }

        return Optional.of(
                result(
                        request,
                        data,
                        ResolveStatus.INFERRED,
                        best.representationId(),
                        best.values()
                )
        );
    }

    private Optional<List<String>> convertValues(
            List<String> values,
            AutofillDataRepresentation source,
            FieldObservationRequest target
    ) {
        if (target.disabled()
                || target.readOnly()
                || values.isEmpty()
                || values.stream().anyMatch(value -> value == null || value.isBlank())) {
            log.debug(
                    "Cannot convert values for client field {}: disabled={}, readOnly={}, count={}",
                    target.clientFieldId(),
                    target.disabled(),
                    target.readOnly(),
                    values.size()
            );
            return Optional.empty();
        }

        if (target.controlType() == FieldControlType.UNKNOWN)
            return Optional.empty();

        // A binary checkbox has no "submitted option" to select: it needs an explicit boolean state.
        // Convert only unambiguous true/false or yes/no.
        if (target.controlType() == FieldControlType.CHECKBOX) {
            if (values.size() != 1)
                return Optional.empty();

            String value = source == null
                    ? values.getFirst()
                    : sourceOptionLabel(source, values.getFirst()).orElse(values.getFirst());
            Optional<Boolean> checked = fieldNormalizer.booleanValue(value);

            if (checked.isPresent() && target.required() && !checked.get())
                return Optional.empty(); // HTML required checkbox must be checked.

            return checked.map(state -> List.of(state.toString()));
        }

        // Don't force a boolean into an arbitrary free-text field.
        // Checkbox answers can still map to choice controls with explicit Yes/No options.
        if (source != null
                && source.getControlType() == FieldControlType.CHECKBOX
                && (target.options() == null || target.options().isEmpty())
        ) {
            return Optional.empty();
        }

        // Option-based targets: SELECT, RADIO_GROUP, CHECKBOX_GROUP, CUSTOM, etc.
        if (target.options() != null && !target.options().isEmpty()) {
            if (!target.multiple() && values.size() != 1) {
                log.debug(
                        "Cannot convert multiple values for single-select target field {}: values={}",
                        target,
                        values
                );
                return Optional.empty();
            }

            Set<String> converted = new LinkedHashSet<>();

            for (String value : values) {
                Optional<String> mapped = matchTargetOption(source, value, target.options());

                if (mapped.isEmpty() || !converted.add(mapped.get())) {
                    log.debug(
                            "Cannot map an answer to an option for client field {}.",
                            target.clientFieldId()
                    );
                    return Optional.empty();
                }
            }

            return Optional.of(List.copyOf(converted));
        }

        // Don't treat an option-based field with missing options as a text field.
        if (values.size() != 1 || !isScalarTarget(target.controlType())) {
            log.debug(
                    "Cannot convert {} values for client field {} and control type {}.",
                    values.size(),
                    target.clientFieldId(),
                    target.controlType()
            );
            return Optional.empty();
        }

        String value = values.getFirst();

        if (source != null) {
            Optional<String> label = sourceOptionLabel(source, value);

            if (label.isPresent()) {
                value = label.get();
            } else if (isOptionSource(source.getControlType())) {
                return Optional.empty();
            }
        }

        if (!isValidScalar(value, target)) {
            log.debug(
                    "Cannot convert scalar value for client field {} (control type {}).",
                    target.clientFieldId(),
                    target.controlType()
            );
            return Optional.empty();
        }

        return Optional.of(List.of(value));
    }

    private Optional<String> matchTargetOption(
            AutofillDataRepresentation source,
            String savedValue,
            List<FieldOptionRequest> options
    ) {
        Optional<String> sourceLabel = source == null ? Optional.empty() : sourceOptionLabel(source, savedValue);
        String meaningfulValue = sourceLabel.orElse(savedValue);

        if (source != null && source.getControlType() == FieldControlType.CHECKBOX) {
            Optional<Boolean> checked = fieldNormalizer.booleanValue(savedValue);

            if (checked.isEmpty())
                return Optional.empty();

            // Convert boolean state to the visible Yes/No label before mapping to the target site's submitted
            // code (Y/N, 1/0, etc.).
            meaningfulValue = checked.get() ? "yes" : "no";
        }

        List<FieldOptionRequest> available = options.stream()
                .filter(fieldNormalizer::isAvailable)
                .filter(option ->
                        option.submittedValue() != null && !option.submittedValue().isBlank())
                .toList();

        // Java lambdas require a final captured value.
        // Select the meaningful label once, then compare that against all available options.
        String labelToMatch = normalizeValue(meaningfulValue);

        List<FieldOptionRequest> labels = available.stream()
                .filter(option -> normalizeValue(option.label()).equals(labelToMatch))
                .toList();

        if (labels.size() == 1)
            return Optional.of(labels.getFirst().submittedValue());

        if (labels.size() > 1 || sourceLabel.isPresent()) {
            // If the original control had a known label, a mismatched target label must never be accepted just
            // because its submitted code happens to match.
            return Optional.empty();
        }

        // Scalar sources (TEXT, etc.) may contain the submitted option code itself.
        List<FieldOptionRequest> codes = available.stream()
                .filter(option ->
                        normalizeValue(option.submittedValue()).equals(normalizeValue(savedValue)))
                .toList();

        return codes.size() == 1 ? Optional.of(codes.getFirst().submittedValue()) : Optional.empty();
    }

    private Optional<String> sourceOptionLabel(AutofillDataRepresentation representation, String savedValue) {
        FieldObservation observation = representation.getSourceObservation();

        if (observation == null || observation.getOptions() == null) {
            log.debug(
                    "No source options found for representation ID {}.",
                    representation.getId()
            );
            return Optional.empty();
        }

        String normalized = normalizeValue(savedValue);

        List<FieldOption> matches = observation.getOptions().stream()
                .filter(option -> !option.isPlaceholder())
                .filter(option ->
                        normalizeValue(option.getSubmittedValue()).equals(normalized)
                                || normalizeValue(option.getLabel()).equals(normalized))
                .toList();

        if (matches.size() != 1 || matches.getFirst().getLabel() == null || matches.getFirst().getLabel().isBlank()) {
            log.debug(
                    "No unique source label match found for representation ID {}.",
                    representation.getId()
            );
            return Optional.empty();
        }

        return Optional.of(matches.getFirst().getLabel().strip());
    }

    private boolean isOptionSource(FieldControlType type) {
        return switch (type) {
            case SELECT, RADIO_GROUP, CHECKBOX_GROUP, CUSTOM -> true;
            default -> false;
        };
    }

    private boolean isScalarTarget(FieldControlType type) {
        return switch (type) {
            case TEXT, TEXTAREA, EMAIL, URL, NUMBER, DATE, DATETIME, PASSWORD -> true;
            default -> false;
        };
    }

    private boolean isValidScalar(String value, FieldObservationRequest target) {
        if (value == null || value.isBlank())
            return false;

        return switch (target.controlType()) {
            case TEXT, TEXTAREA, PASSWORD -> true;
            case EMAIL -> value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
            case URL -> isValidUrl(value);
            case NUMBER -> isValidNumber(value, target.min(), target.max());
            case DATE -> isValidDate(value);
            case DATETIME -> isValidDateTime(value);
            default -> false;
        };
    }

    private boolean isValidNumber(String value, String min, String max) {
        try {
            BigDecimal number = new BigDecimal(value);

            if (min != null && !min.isBlank() && number.compareTo(new BigDecimal(min)) < 0)
                return false;

            return max == null || max.isBlank() || number.compareTo(new BigDecimal(max)) <= 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private boolean isValidUrl(String value) {
        try {
            URI uri = URI.create(value);

            return uri.getHost() != null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean isValidDate(String value) {
        try {
            LocalDate.parse(value);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private boolean isValidDateTime(String value) {
        try {
            LocalDateTime.parse(value);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private String normalizeValue(String value) {
        if (value == null)
            return "";

        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public boolean needsMultiChoiceReview(ResolvedField preview, FieldObservationRequest target) {
        if (!target.multiple() || (
                target.controlType() != FieldControlType.SELECT
                && target.controlType() != FieldControlType.CHECKBOX_GROUP
                && target.controlType() != FieldControlType.CUSTOM
        )) {
            return false;
        }

        if (preview.representationId() == null || target.options() == null)
            return true;

        Optional<AutofillDataRepresentation> saved = representationRepository.findById(preview.representationId());

        if (saved.isEmpty() || saved.get().getSourceObservation() == null)
            return true;

        FieldObservation source = saved.get().getSourceObservation();
        if (source.getOptions().isEmpty()) {
            // A text answer cannot tell us which additional choices were omitted.
            return true;
        }

        Set<String> knownLabels = source.getOptions().stream()
                .filter(fieldNormalizer::isAvailable)
                .map(FieldOption::getLabel)
                .map(this::normalizeValue)
                .collect(Collectors.toSet());

        // Extra available choices do not invalidate converted values, but they could represent additional true
        // answers the old form never offered.
        return target.options()
                .stream()
                .filter(fieldNormalizer::isAvailable)
                .map(FieldOptionRequest::label)
                .map(this::normalizeValue)
                .anyMatch(label -> !knownLabels.contains(label));
    }

    private record ConvertedAnswer(
            Long representationId,
            List<String> values
    ) { }

    private ResolvedField result(
            FieldObservationRequest request,
            AutofillData data,
            ResolveStatus status,
            Long representationId,
            List<String> values
    ) {
        return new ResolvedField(
                request.clientFieldId(),
                status,
                data.getId(),
                representationId,
                data.getDisplayName(),
                List.copyOf(values)
        );
    }
}
