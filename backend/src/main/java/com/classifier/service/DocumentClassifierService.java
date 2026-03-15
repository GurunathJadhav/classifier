package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DocumentClassifierService {

    private final BedrockClassifierService bedrockService;

    @Value("${app.classification.threshold:0.8}")
    private double threshold;

    private static final Map<String, List<String>> RULES = Map.of(
        "INSURANCE_POLICY", List.of("policy", "coverage", "premium", "insured"),
        "CLAIMS_DOCUMENT", List.of(
            "claim",
            "claim form",
            "collision",
            "auto collision",
            "accident",
            "incident",
            "vehicle",
            "policyholder",
            "coverage id"
        ),
        "MEDICAL_REPORT", List.of("diagnosis", "provider", "treatment", "medical"),
        "INVOICE", List.of("invoice", "amount due", "bill to", "total"),
        "ID_PROOF", List.of("passport", "license", "identity", "birth")
    );

    public ClassificationResult classify(String text) {
        if (text == null || text.isBlank()) {
            return new ClassificationResult("UNKNOWN", 0.0);
        }

        String lowerText = text.toLowerCase();

        if (lowerText.contains("claim form")
            || lowerText.contains("auto collision")
            || lowerText.contains("collision claim")) {
            return new ClassificationResult("CLAIMS_DOCUMENT", 0.95);
        }

        Map<String, Double> scores = new HashMap<>();

        RULES.forEach((type, keywords) -> {
            long matches = keywords.stream().filter(lowerText::contains).count();
            scores.put(type, (double) matches / keywords.size());
        });

        String bestType = scores.entrySet().stream()
            .max(Map.Entry.comparingByValue())
            .filter(e -> e.getValue() >= threshold)
            .map(Map.Entry::getKey)
            .orElse("UNKNOWN");

        if ("UNKNOWN".equals(bestType)) {
            return bedrockService.classify(text);
        }

        return new ClassificationResult(bestType, scores.getOrDefault(bestType, 0.0));
    }
}
