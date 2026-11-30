package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.resolve.FieldObservationRequest;
import com.hhs.autofill_application.autofill.dto.resolve.FieldOptionRequest;
import com.hhs.autofill_application.autofill.entity.FieldObservation;
import com.hhs.autofill_application.autofill.entity.FieldOption;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.*;

@Service
public class FieldNormalizer {
    // Generic labels require nearby context to distinguish, for example,
    // "Country" under "Citizenship" from "Country" under "Residence".
    private static final Set<String> CONTEXT_DEPENDENT_LABELS = Set.of(
            "name", "address", "country", "city", "date", "number", "experience", "answer", "value"
    );

    // Standard HTML autocomplete tokens are metadata, not learned synonyms.
    // Keep their interpretation in one dictionary rather than inline branches.
    private static final Map<String, String> NAME_AUTOCOMPLETE_HINTS = Map.of(
            "given-name", "first name",
            "family-name", "last name",
            "name", "full name"
    );

    public boolean isMatchable(FieldObservationRequest request) {
        // Blank user answers are valid. Only identity/structure is required here.
        return request != null
                && request.clientFieldId() != null
                && !request.clientFieldId().isBlank()
                && request.controlType() != null
                && !semanticQuestion(request).isBlank();
    }

    public String normalize(FieldObservationRequest request) {
        String question = semanticQuestion(request);

        if (question.isBlank())
            return "";

        String context = normalizeText(request.fieldContext());

        // Avoid duplicated text and generic page metadata in embeddings.
        if (context == null || question.contains(context) || context.contains(question))
            return "question: " + question;

        return "question: " + question + "\ncontext: " + context;
    }

    public String semanticQuestion(FieldObservationRequest request) {
        return buildQuestion(
                request.label(),
                request.ariaLabel(),
                request.placeholder(),
                request.fieldName(),
                request.htmlId(),
                request.fieldContext(),
                request.autocomplete()
        );
    }

    public String semanticQuestion(FieldObservation observation) {
        return buildQuestion(
                observation.getLabel(),
                observation.getAriaLabel(),
                observation.getPlaceholder(),
                observation.getFieldName(),
                observation.getHtmlId(),
                observation.getFieldContext(),
                observation.getAutocomplete()
        );
    }

    private String buildQuestion(
            String label,
            String ariaLabel,
            String placeholder,
            String fieldName,
            String htmlId,
            String context,
            String autocomplete
    ) {
        String primary = firstMeaningful(label, ariaLabel, placeholder);

        if (primary == null) {
            // HTML identifiers are fallback hints, not preferred semantic metadata.
            primary = firstMeaningful(humanize(fieldName), humanize(htmlId));
        }

        String normalizedContext = normalizeText(context);

        // Standard browser autocomplete tokens can disambiguate a vague label.
        // An unqualified "Name" is NOT assumed to mean first or last name.
        if ("name".equals(primary)) {
            String hint = normalizeText(autocomplete);

            if (hint != null) {
                // Autocomplete may have multiple tokens, e.g. "section-user given-name".
                for (String token : hint.split("\\s+")) {
                    String canonical = NAME_AUTOCOMPLETE_HINTS.get(token);

                    if (canonical != null)
                        return canonical;
                }
            }
        }

        if (primary == null)
            return normalizedContext == null ? "" : normalizedContext;

        if (CONTEXT_DEPENDENT_LABELS.contains(primary)
                && normalizedContext != null
                && !normalizedContext.equals(primary)
        ) {
            return primary + " " + normalizedContext;
        }

        return primary;
    }

    private String firstMeaningful(String... values) {
        for (String value : values) {
            String normalized = normalizeText(value);

            if (normalized != null)
                return normalized;
        }

        return null;
    }

    private String humanize(String value) {
        return value == null ? null
                : value.replaceAll("([a-z])([A-Z])", "$1 $2")
                .replace('_', ' ')
                .replace('-', ' ');
    }

    // Centralized eligibility checks for incoming and persisted options.
    // These are technical checks, not user-defined blacklist/policy rules.
    public boolean isAvailable(FieldOptionRequest option) {
        return option != null && !option.placeholder() && !option.disabled();
    }

    public boolean isAvailable(FieldOption option) {
        return option != null && !option.isPlaceholder() && !option.isDisabled();
    }

    public Optional<Boolean> booleanValue(String text) {
        // Boolean semantics are different from an HTML checkbox's submitted
        // value (which may be "on" or an arbitrary code).
        String normalized = normalizeText(text);

        if ("true".equals(normalized) || "yes".equals(normalized))
            return Optional.of(true);

        if ("false".equals(normalized) || "no".equals(normalized))
            return Optional.of(false);

        return Optional.empty();
    }

    public String normalizeText(String value) {
        if (value == null)
            return null;

        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replaceAll("(?U)\\s+", " ")
                .strip()
                .toLowerCase(Locale.ROOT);

        return normalized.isEmpty() ? null : normalized;
    }
}
