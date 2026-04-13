package com.classifier.dto;

public record QueueStatus(
    String queueName,
    long visibleMessages,
    long inFlightMessages
) {}
