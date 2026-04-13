package com.classifier.dto;

public record DocumentQueueMessage(
    String jobId,
    double routingScore,
    String note
) {}
