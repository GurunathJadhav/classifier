package com.classifier.dto;

public record TextExtractionResult(
    String text,
    double averageConfidence,
    int totalPages,
    java.util.Map<String, String> queries
) {
    public TextExtractionResult(String text, double averageConfidence, int totalPages) {
        this(text, averageConfidence, totalPages, java.util.Collections.emptyMap());
    }
}
