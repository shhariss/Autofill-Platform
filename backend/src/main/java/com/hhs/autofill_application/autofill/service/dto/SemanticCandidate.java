package com.hhs.autofill_application.autofill.service.dto;

public record SemanticCandidate(
        long observationId,
        long autofillDataId,
        double score
) { }
