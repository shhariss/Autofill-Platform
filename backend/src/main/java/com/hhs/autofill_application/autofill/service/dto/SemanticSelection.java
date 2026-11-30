package com.hhs.autofill_application.autofill.service.dto;

import com.hhs.autofill_application.autofill.enums.SemanticSelectionState;
import com.hhs.autofill_application.common.util.InternalOnly;

// This record describes an evaluation result, NOT a persisted observation.
@InternalOnly
public record SemanticSelection(
        SemanticSelectionState state,
        MatchDecision match
) { }
