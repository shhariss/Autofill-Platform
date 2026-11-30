package com.hhs.autofill_application.autofill.common;

// Constants related to vector search and semantic matching.
public final class VectorConstants {
    private VectorConstants() {}

    public static final String DOCUMENT_PREFIX = "search_document: ";
    public static final String QUERY_PREFIX = "search_query: ";

    public static final int DEFAULT_TOP_K = 20;

    public static final long SEMANTIC_RETRY_DELAY_MS = 1_000;

    public static final double MIN_SEMANTIC_SCORE = 0.82;
    public static final double MIN_SCORE_GAP = 0.12;
}
