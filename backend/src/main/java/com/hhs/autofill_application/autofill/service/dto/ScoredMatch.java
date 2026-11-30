package com.hhs.autofill_application.autofill.service.dto;

import com.hhs.autofill_application.common.util.InternalOnly;

@InternalOnly
public record ScoredMatch(
        MatchDecision decision,
        double score
) { }
