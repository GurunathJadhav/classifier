package com.classifier.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "document_jobs")
@Getter
@Setter
public class DocumentJob {

    @Id
    private String id;

    private String fileName;

    private String packetId;

    private String packetName;

    private String s3Bucket;

    private String s3Key;

    private String queueName;

    private String documentType;

    private Double confidence;

    private Double textractConfidence;

    private Double routingScore;

    private Integer totalPages;

    @Column(length = 2000)
    private String matchedKeywords;

    @Enumerated(EnumType.STRING)
    private DocumentStatus status;

    private String coverageId;

    private String spokenKey;

    private String policyNo;

    private String claimNo;

    private String dateOfService;

    @Column(length = 2000)
    private String rejectionReason;

    private String reviewedBy;

    private Instant reviewedAt;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String rawText;

    private Instant createdAt;

    private Instant updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = Instant.now();
    }
}
