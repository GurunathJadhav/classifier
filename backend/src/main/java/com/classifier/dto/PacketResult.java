package com.classifier.dto;

public record PacketResult(
    String packetId,
    String fileName,
    String status,
    int totalDocuments,
    int completedDocuments,
    int reviewDocuments,
    int exceptionDocuments,
    int failedDocuments,
    int processingDocuments,
    String s3Bucket,
    String s3Key,
    String createdAt,
    String updatedAt
) {}
