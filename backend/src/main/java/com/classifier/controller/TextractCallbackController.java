package com.classifier.controller;

import com.classifier.model.SnsMessage;
import com.classifier.service.TextractService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

@RestController
@RequestMapping("/api/v1/textract")
@RequiredArgsConstructor
@Slf4j
public class TextractCallbackController {

    private final ObjectMapper objectMapper;
    private final TextractService textractService;
    private final RestTemplate restTemplate;

    @PostMapping("/callback")
    public ResponseEntity<Void> handleCallback(
        @RequestHeader(value = "x-amz-sns-message-type", required = false) String messageType,
        @RequestBody String body
    ) {
        try {
            SnsMessage message = objectMapper.readValue(body, SnsMessage.class);
            String resolvedType = messageType != null ? messageType : message.getType();

            if ("SubscriptionConfirmation".equals(resolvedType)) {
                if (message.getSubscribeURL() != null) {
                    log.info("Confirming Textract SNS subscription: {}", message.getSubscribeURL());
                    restTemplate.getForObject(message.getSubscribeURL(), String.class);
                }
                return ResponseEntity.ok().build();
            }

            if ("Notification".equals(resolvedType)) {
                String textractJobId = extractJobId(message.getMessage());
                if (textractJobId != null) {
                    textractService.handleCallback(textractJobId);
                } else {
                    log.warn("Textract callback missing JobId");
                }
                return ResponseEntity.ok().build();
            }

            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to process Textract callback", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    private String extractJobId(String messageJson) {
        try {
            JsonNode node = objectMapper.readTree(messageJson);
            if (node.has("JobId")) {
                return node.get("JobId").asText();
            }
            if (node.has("jobId")) {
                return node.get("jobId").asText();
            }
        } catch (Exception e) {
            log.warn("Failed to parse Textract message JSON", e);
        }
        return null;
    }
}
