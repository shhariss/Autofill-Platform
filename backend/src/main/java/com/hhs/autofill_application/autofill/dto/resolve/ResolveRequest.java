package com.hhs.autofill_application.autofill.dto.resolve;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ResolveRequest(
        @NotEmpty
        @Size(max = AutofillLimits.FIELDS_PER_BATCH_MAX)
        List<@NotNull @Valid FieldObservationRequest> fields
) { }
