package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class BedrockClassifierService {

    private static final int MAX_TEXT_CHARS = 3000;

    private final BedrockRuntimeClient bedrockClient;
    private final ObjectMapper objectMapper;

    @Value("${app.bedrock.enabled:false}")
    private boolean bedrockEnabled;

    @Value("${app.aws.enabled:false}")
    private boolean awsEnabled;

    @Value("${aws.bedrock.modelId}")
    private String modelId;

    public ClassificationResult classify(String text) {
        if (!bedrockEnabled || !awsEnabled) {
            return new ClassificationResult("UNKNOWN", 0.0, List.of());
        }

        try {
            String truncated = text.length() > MAX_TEXT_CHARS ? text.substring(0, MAX_TEXT_CHARS) : text;

            String instruction =
                "You are a document classification expert. Read the following document text and classify it.\n\n"
                + "Choose EXACTLY ONE label from this list:\n"
                + "  INSURANCE_POLICY  - insurance policies, coverage documents, policy declarations\n"
                + "  CLAIMS_DOCUMENT   - insurance claims, loss reports, claim forms, adjuster reports\n"
                + "  MEDICAL_REPORT    - medical records, diagnosis, discharge summaries, lab reports\n"
                + "  INVOICE           - invoices, bills, receipts, purchase orders, payment documents\n"
                + "  ID_PROOF          - passports, driver licenses, identity cards, national IDs\n"
                + "  UNKNOWN           - only if none of the above clearly apply\n\n"
                + "Respond with ONLY the label, nothing else. No explanation, no punctuation.\n\n"
                + "Document text:\n" + truncated;

            String prompt = "\n\nHuman: " + instruction + "\n\nAssistant:";

            String payload = objectMapper.writeValueAsString(Map.of(
                "prompt", prompt,
                "max_tokens_to_sample", 20,
                "temperature", 0.0,
                "stop_sequences", List.of("\n\nHuman:")
            ));

            InvokeModelRequest request = InvokeModelRequest.builder()
                .modelId(modelId)
                .contentType("application/json")
                .accept("application/json")
                .body(SdkBytes.fromUtf8String(payload))
                .build();

            InvokeModelResponse response = bedrockClient.invokeModel(request);
            String raw = response.body().asUtf8String();
            log.debug("Bedrock raw response: {}", raw);

            JsonNode node = objectMapper.readTree(raw);
            String label = extractLabel(node);

            if (label == null || label.isBlank()) {
                log.warn("Bedrock returned empty label");
                return new ClassificationResult("UNKNOWN", 0.0, List.of());
            }

            String normalized = normalizeLabel(label);
            double confidence = "UNKNOWN".equals(normalized) ? 0.5 : 0.9;
            log.info("Bedrock classified as: {} (raw='{}')", normalized, label.trim());
            return new ClassificationResult(normalized, confidence, List.of("bedrock-ai"));

        } catch (Exception e) {
            log.warn("Bedrock classification failed: {}", e.getMessage());
            return new ClassificationResult("UNKNOWN", 0.0, List.of());
        }
    }

    private String extractLabel(JsonNode node) {
        if (node.has("completion")) {
            return node.get("completion").asText();
        }
        if (node.has("content") && node.get("content").isArray() && node.get("content").size() > 0) {
            JsonNode first = node.get("content").get(0);
            if (first.has("text")) {
                return first.get("text").asText();
            }
        }
        return null;
    }

    private String normalizeLabel(String raw) {
        String upper = raw.trim().toUpperCase();
        if (upper.contains("INSURANCE_POLICY") || upper.contains("INSURANCE POLICY")) return "INSURANCE_POLICY";
        if (upper.contains("CLAIMS_DOCUMENT") || upper.contains("CLAIMS DOCUMENT") || upper.contains("CLAIM")) return "CLAIMS_DOCUMENT";
        if (upper.contains("MEDICAL_REPORT") || upper.contains("MEDICAL REPORT") || upper.contains("MEDICAL")) return "MEDICAL_REPORT";
        if (upper.contains("INVOICE")) return "INVOICE";
        if (upper.contains("ID_PROOF") || upper.contains("ID PROOF") || upper.contains("IDENTITY")) return "ID_PROOF";
        return "UNKNOWN";
    }
}
