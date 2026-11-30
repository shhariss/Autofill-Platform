package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.service.dto.IndexableObservation;
import com.hhs.autofill_application.autofill.service.dto.SemanticCandidate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static com.hhs.autofill_application.autofill.common.VectorConstants.DEFAULT_TOP_K;

@Slf4j
@Service
@RequiredArgsConstructor
public class SemanticVectorStoreService {
    private final VectorStore vectorStore;
    private final SemanticEmbeddingService embeddingService;

    public void indexObservation(IndexableObservation snapshot) {
        Document document = Document.builder()
                .id(documentId(snapshot.observationId()))
                .text(embeddingService.prepareObservationText(snapshot.normalizedText()))
                .metadata("observationId", snapshot.observationId().toString())
                .metadata("autofillDataId", snapshot.autofillDataId().toString())
                .metadata("userId", snapshot.userId().toString())
                .build();

        vectorStore.add(List.of(document));
    }


    public List<SemanticCandidate> findSimilar(
            AutofillContext context,
            String normalizedText
    ) {
        FilterExpressionBuilder filter = new FilterExpressionBuilder();

        SearchRequest request = SearchRequest.builder()
                .query(embeddingService.prepareQueryText(normalizedText))
                .topK(DEFAULT_TOP_K)
                .filterExpression(filter.eq("userId", context.userId().toString()).build())
                .build();

        List<Document> results = vectorStore.similaritySearch(request);

        return results.stream()
                // Verify that returned metadata also matches the requested user.
                .filter(document ->
                        context.userId().toString().equals(document.getMetadata().get("userId")))
                .map(document -> new SemanticCandidate(
                        Long.parseLong(document.getMetadata().get("observationId").toString()),
                        Long.parseLong(document.getMetadata().get("autofillDataId").toString()),
                        document.getScore() == null ? 0.0 : document.getScore()
                ))
                .toList();
    }


    public void deleteObservation(Long observationId) {
        vectorStore.delete(List.of(documentId(observationId)));
    }

    private String documentId(Long observationId) {
        String key = "field-observation:" + observationId;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
