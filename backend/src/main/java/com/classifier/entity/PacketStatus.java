package com.classifier.entity;

public enum PacketStatus {
    RECEIVED,
    UNPACKING,
    PROCESSING,
    REVIEW_REQUIRED,
    COMPLETED,
    PARTIAL_FAILURE,
    FAILED
}
