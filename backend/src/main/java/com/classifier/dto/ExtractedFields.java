package com.classifier.dto;

public record ExtractedFields(
    String coverageId,
    String policyNo,
    String claimNo,
    String dateOfService
) {}
