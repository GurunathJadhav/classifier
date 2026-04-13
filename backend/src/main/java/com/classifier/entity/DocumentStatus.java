package com.classifier.entity;

public enum DocumentStatus {
    INTAKE_RECEIVED,
    UNPACKING,
    QUEUED_FOR_CLASSIFICATION,
    CLASSIFYING,
    QUEUED_FOR_AI,
    REVIEW_REQUIRED,
    EXCEPTION,
    COMPLETED,
    FAILED,
    REJECTED
}
