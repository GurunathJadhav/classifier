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

@Service
@RequiredArgsConstructor
@Slf4j
public class BedrockClassifierService {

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
            return new ClassificationResult("UNKNOWN", 0.0);
        }

        try {
            String prompt = "Classify this document into one label: INSURANCE_POLICY, CLAIMS_DOCUMENT, MEDICAL_REPORT, INVOICE, ID_PROOF, UNKNOWN. "
                + "Return only the label. Text: " + text.substring(0, Math.min(text.length(), 1200));

            String payload = "{\"prompt\":\"" + prompt.replace("\"", "\\\"") + "\"," +
                "\"max_tokens_to_sample\":10,\"temperature\":0.2}";

            InvokeModelRequest request = InvokeModelRequest.builder()
                .modelId(modelId)
                .contentType("application/json")
                .accept("application/json")
                .body(SdkBytes.fromUtf8String(payload))
                .build();

            InvokeModelResponse response = bedrockClient.invokeModel(request);
            String raw = response.body().asUtf8String();
            JsonNode node = objectMapper.readTree(raw);
            String label = null;

            if (node.has("completion")) {
                label = node.get("completion").asText();
            } else if (node.has("content") && node.get("content").isArray() && node.get("content").size() > 0) {
                JsonNode first = node.get("content").get(0);
                if (first.has("text")) {
                    label = first.get("text").asText();
                }
            }

            if (label == null) {
                return new ClassificationResult("UNKNOWN", 0.0);
            }

            String normalized = label.trim().replaceAll("[^A-Z_]", "");
            if (normalized.isBlank()) {
                normalized = "UNKNOWN";
            }
            return new ClassificationResult(normalized, 0.9);
        } catch (Exception e) {
            log.warn("Bedrock classification failed", e);
            return new ClassificationResult("UNKNOWN", 0.0);
        }
    }
}
