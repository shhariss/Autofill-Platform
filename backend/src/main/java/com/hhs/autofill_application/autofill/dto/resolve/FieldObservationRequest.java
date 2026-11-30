package com.hhs.autofill_application.autofill.dto.resolve;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record FieldObservationRequest(
        @NotBlank
        @Size(max = AutofillLimits.CLIENT_FIELD_ID_MAX)
        String clientFieldId,

        @NotBlank
        @Size(max = AutofillLimits.PAGE_ORIGIN_MAX)
        String pageOrigin,

        @Size(max = AutofillLimits.PAGE_TITLE_MAX)
        String pageTitle,

        @Size(max = AutofillLimits.FIELD_CONTEXT_MAX)
        String fieldContext,

        @Size(max = AutofillLimits.FIELD_LABEL_MAX)
        String label,

        @Size(max = AutofillLimits.FIELD_LABEL_MAX)
        String ariaLabel,

        @Size(max = AutofillLimits.PLACEHOLDER_MAX)
        String placeholder,

        @Size(max = AutofillLimits.FIELD_NAME_MAX)
        String fieldName,

        @Size(max = AutofillLimits.HTML_ID_MAX)
        String htmlId,

        @Size(max = AutofillLimits.INPUT_TYPE_MAX)
        String inputType,

        @Size(max = AutofillLimits.AUTOCOMPLETE_MAX)
        String autocomplete,

        @NotNull
        FieldControlType controlType,

        boolean required,
        boolean multiple,
        boolean readOnly,
        boolean disabled,

        @Size(max = AutofillLimits.CONSTRAINT_VALUE_MAX)
        String min,

        @Size(max = AutofillLimits.CONSTRAINT_VALUE_MAX)
        String max,

        @Size(max = AutofillLimits.CONSTRAINT_VALUE_MAX)
        String step,

        @Size(max = AutofillLimits.FIELD_PATTERN_MAX)
        String pattern,

        @Size(max = AutofillLimits.FIELD_OPTIONS_MAX)
        List<@NotNull @Valid FieldOptionRequest> options,

        @Size(max = AutofillLimits.CURRENT_VALUES_MAX)
        List<@NotNull @Size(max = AutofillLimits.RESPONSE_VALUE_MAX) String> currentValues
) { }
