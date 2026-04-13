package com.classifier.service;

import com.classifier.model.S3Event;
import com.classifier.model.S3EventRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntakeQueueMessageHandler {

    private final ObjectMapper objectMapper;
    private final PacketIntakeService packetIntakeService;

    public void handle(String payload) throws Exception {
        S3Event s3Event = objectMapper.readValue(payload, S3Event.class);
        if (s3Event.getRecords() == null) {
            return;
        }

        for (S3EventRecord record : s3Event.getRecords()) {
            if (record.getS3() == null || record.getS3().getBucket() == null || record.getS3().getObject() == null) {
                continue;
            }
            String bucket = record.getS3().getBucket().getName();
            String rawKey = record.getS3().getObject().getKey();
            String key = rawKey == null ? null : URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
            if (key != null && key.startsWith("incoming/") && key.toLowerCase().endsWith(".zip")) {
                log.info("Intake queue received packet s3://{}/{}", bucket, key);
                packetIntakeService.processIncomingPacket(bucket, key);
            }
        }
    }
}
