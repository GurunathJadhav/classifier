package com.classifier.dto;

public record DocumentResult(
    String jobId,
    String fileName,
    String documentType,
    double confidence,
    String status,
    String rejectionReason,
    String reviewedBy,
    String reviewedAt,
    ExtractedFields fields,
    PolicyData policyData,
    String s3Bucket,
    String s3Key,
    String createdAt,
    String updatedAt
) {}
