package com.classifier.dto;

public record PolicyData(
    String coverageId,
    String policyHolder,
    String policyStatus,
    String planName
) {}
