package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import static com.hhs.autofill_application.autofill.common.VectorConstants.DOCUMENT_PREFIX;
import static com.hhs.autofill_application.autofill.common.VectorConstants.QUERY_PREFIX;

@Slf4j
@Service
@RequiredArgsConstructor
public class SemanticEmbeddingService {
    private final EmbeddingModel embeddingModel;

    public float[] embedObservation(String normalizedText) {
        return embeddingModel.embed(prepareObservationText(normalizedText));
    }

    public float[] embedQuery(String normalizedText) {
        return embeddingModel.embed(prepareQueryText(normalizedText));
    }

    public String prepareObservationText(String normalizedText) {
        return prepare(DOCUMENT_PREFIX, normalizedText);
    }

    public String prepareQueryText(String normalizedText) {
        return prepare(QUERY_PREFIX, normalizedText);
    }

    private String prepare(String prefix, String normalizedText) {
        if (normalizedText == null || normalizedText.isBlank()) {
            log.warn("Attempted to prepare an embedding for empty text.");
            throw new InvalidResourceStateException("Cannot embed empty text.");
        }

        return prefix + normalizedText;
    }
}
