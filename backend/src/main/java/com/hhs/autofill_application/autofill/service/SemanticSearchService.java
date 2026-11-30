package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.service.dto.IndexableObservation;
import com.hhs.autofill_application.autofill.service.dto.SemanticCandidate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SemanticSearchService {
    private final SemanticVectorStoreService vectorStoreService;
    private final ObservationIndexSnapshotService snapshotService;

    public List<SemanticCandidate> findCandidates(AutofillContext context, String normalizedText) {
        if (normalizedText == null || normalizedText.isBlank()) {
            log.debug("Normalized text is null or blank, returning empty candidate list.");
            return List.of();
        }

        List<SemanticCandidate> candidates = vectorStoreService.findSimilar(context, normalizedText);
        Map<Long, SemanticCandidate> bestByData = new HashMap<>();

        for (SemanticCandidate candidate : candidates) {
            Optional<IndexableObservation> snapshot = snapshotService.loadEligible(context, candidate.observationId());

            if (snapshot.isEmpty() || !snapshot.get().autofillDataId().equals(candidate.autofillDataId())
            ) {
                continue;
            }

            bestByData.merge(
                    candidate.autofillDataId(),
                    candidate,
                    (existing, incoming) ->
                            existing.score() >= incoming.score() ? existing : incoming
            );
        }

        List<SemanticCandidate> results =
                bestByData.values().stream()
                        .sorted(Comparator.comparingDouble(SemanticCandidate::score).reversed())
                        .toList();

        log.debug("Found {} valid semantic candidates.", results.size());
        return results;
    }
}
