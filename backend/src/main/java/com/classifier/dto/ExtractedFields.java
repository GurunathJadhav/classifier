package com.classifier.dto;

public record ExtractedFields(
    String coverageId,
    String spokenKey,
    String policyNo,
    String claimNo,
    String dateOfService
) {}
