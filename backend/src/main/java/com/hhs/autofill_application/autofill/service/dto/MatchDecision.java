package com.hhs.autofill_application.autofill.service.dto;

import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.entity.FieldObservation;
import com.hhs.autofill_application.autofill.enums.MatchMethod;
import com.hhs.autofill_application.common.util.InternalOnly;

@InternalOnly
public record MatchDecision(
        FieldObservation observation,
        AutofillData autofillData,
        MatchMethod method
) { }
