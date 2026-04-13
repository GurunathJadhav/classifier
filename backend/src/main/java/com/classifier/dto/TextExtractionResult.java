package com.classifier.dto;

public record TextExtractionResult(
    String text,
    double averageConfidence,
    int totalPages
) {}
