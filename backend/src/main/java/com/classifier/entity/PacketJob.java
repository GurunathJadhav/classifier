package com.classifier.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "packet_jobs")
@Getter
@Setter
public class PacketJob {

    @Id
    private String id;

    private String fileName;

    private String s3Bucket;

    private String s3Key;

    @Enumerated(EnumType.STRING)
    private PacketStatus status;

    private Integer totalDocuments;

    private Integer completedDocuments;

    private Integer reviewDocuments;

    private Integer exceptionDocuments;

    private Integer failedDocuments;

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
