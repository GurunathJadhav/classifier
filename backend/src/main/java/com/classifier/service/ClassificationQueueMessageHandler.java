package com.classifier.service;

import com.classifier.dto.DocumentQueueMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ClassificationQueueMessageHandler {

    private final ObjectMapper objectMapper;
    private final ClassificationOrchestrator classificationOrchestrator;

    public void handle(String payload) throws Exception {
        DocumentQueueMessage message = objectMapper.readValue(payload, DocumentQueueMessage.class);
        classificationOrchestrator.processDocument(message.jobId());
    }
}
