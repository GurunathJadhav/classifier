package com.classifier.dto;

public record DocumentResult(
    String jobId,
    String packetId,
    String packetName,
    String fileName,
    String documentType,
    double confidence,
    double textractConfidence,
    double routingScore,
    int totalPages,
    String queueName,
    String matchedKeywords,
    String status,
    String rejectionReason,
    String reviewedBy,
    String reviewedAt,
    ExtractedFields fields,
    PolicyData policyData,
    String rawText,
    String s3Bucket,
    String s3Key,
    String createdAt,
    String updatedAt
) {}
