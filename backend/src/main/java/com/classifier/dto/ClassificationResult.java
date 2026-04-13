package com.classifier.dto;

import java.util.List;

public record ClassificationResult(String documentType, double confidence, List<String> matchedKeywords) {}
