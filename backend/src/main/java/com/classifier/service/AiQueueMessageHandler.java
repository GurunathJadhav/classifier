package com.classifier.service;

import com.classifier.dto.DocumentQueueMessage;
import com.classifier.entity.DocumentJob;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiQueueMessageHandler {

    private final ObjectMapper objectMapper;
    private final DocumentJobService documentJobService;
    private final ExtractionService extractionService;
    private final ResultService resultService;

    public void handle(String payload) throws Exception {
        DocumentQueueMessage message = objectMapper.readValue(payload, DocumentQueueMessage.class);
        DocumentJob job = documentJobService.findById(message.jobId()).orElseThrow();
        DocumentJob completed = extractionService.completeFromRawText(job);
        resultService.buildAndNotify(completed);
    }
}
