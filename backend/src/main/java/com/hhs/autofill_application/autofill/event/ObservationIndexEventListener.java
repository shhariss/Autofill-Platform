package com.hhs.autofill_application.autofill.event;

import com.hhs.autofill_application.autofill.service.ObservationIndexSnapshotService;
import com.hhs.autofill_application.autofill.service.SemanticVectorStoreService;
import com.hhs.autofill_application.autofill.service.dto.IndexableObservation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ObservationIndexEventListener {
    private final ObservationIndexSnapshotService snapshotService;
    private final ObjectProvider<SemanticVectorStoreService> vectorStoreProvider;

    @Async("semanticIndexExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(ObservationIndexRequestedEvent event) {
        SemanticVectorStoreService vectorStore = vectorStoreProvider.getIfAvailable();

        if (vectorStore == null) {
            log.debug("No semantic vector store available");
            return;
        }

        try {
            Optional<IndexableObservation> snapshot = snapshotService.loadEligible(event.observationId());

            if (snapshot.isPresent()) {
                vectorStore.indexObservation(snapshot.get());
                log.info("Indexed observation {}", event.observationId());
            } else {
                vectorStore.deleteObservation(event.observationId());
                log.debug("Removed ineligible observation {} from vector index.", event.observationId());
            }
        } catch (Exception exception) {
            log.error("Failed to index observation {}", event.observationId(), exception);
        }
    }
}
