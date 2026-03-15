package com.classifier.controller;

import com.classifier.model.S3Event;
import com.classifier.model.S3EventRecord;
import com.classifier.model.SnsMessage;
import com.classifier.service.ClassificationOrchestrator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/sns")
@RequiredArgsConstructor
@Slf4j
public class SNSController {

    private final ObjectMapper objectMapper;
    private final ClassificationOrchestrator orchestrator;
    private final RestTemplate restTemplate;

    @Value("${app.sns.autoConfirm:true}")
    private boolean autoConfirm;

    @PostMapping("/notify")
    public ResponseEntity<Void> handleSnsNotification(
        @RequestHeader(value = "x-amz-sns-message-type", required = false) String messageType,
        @RequestBody String body
    ) {
        try {
            SnsMessage message = objectMapper.readValue(body, SnsMessage.class);
            String resolvedType = messageType != null ? messageType : message.getType();

            if ("SubscriptionConfirmation".equals(resolvedType)) {
                if (autoConfirm && message.getSubscribeURL() != null) {
                    log.info("Confirming SNS subscription: {}", message.getSubscribeURL());
                    restTemplate.getForObject(message.getSubscribeURL(), String.class);
                } else {
                    log.info("SNS subscription confirmation received but autoConfirm is disabled");
                }
                return ResponseEntity.ok().build();
            }

            if ("Notification".equals(resolvedType)) {
                S3Event s3Event = objectMapper.readValue(message.getMessage(), S3Event.class);
                if (s3Event.getRecords() != null) {
                    for (S3EventRecord record : s3Event.getRecords()) {
                        if (record.getS3() == null || record.getS3().getBucket() == null || record.getS3().getObject() == null) {
                            continue;
                        }
                        String bucket = record.getS3().getBucket().getName();
                        String rawKey = record.getS3().getObject().getKey();
                        String key = rawKey == null ? null : URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
                        log.info("SNS triggered for s3://{}/{}", bucket, key);
                        orchestrator.processAsync(bucket, key);
                    }
                }
                return ResponseEntity.ok().build();
            }

            log.warn("Unsupported SNS message type: {}", resolvedType);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to process SNS notification", e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
