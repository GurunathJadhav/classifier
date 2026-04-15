package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import com.classifier.dto.ExtractedFields;
import com.classifier.dto.TextExtractionResult;
import com.classifier.entity.DocumentJob;
import com.classifier.entity.DocumentStatus;
import com.classifier.repository.DocumentJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentJobService {

    private final DocumentJobRepository repository;

    public DocumentJob createJob(
        String packetId,
        String packetName,
        String fileName,
        String bucket,
        String key,
        String queueName
    ) {
        DocumentJob job = new DocumentJob();
        job.setId(UUID.randomUUID().toString());
        job.setPacketId(packetId);
        job.setPacketName(packetName);
        job.setFileName(fileName);
        job.setS3Bucket(bucket);
        job.setS3Key(key);
        job.setQueueName(queueName);
        job.setStatus(DocumentStatus.QUEUED_FOR_CLASSIFICATION);
        return repository.save(job);
    }

    public DocumentJob markClassifying(DocumentJob job, String queueName) {
        job.setQueueName(queueName);
        job.setStatus(DocumentStatus.CLASSIFYING);
        return repository.save(job);
    }

    public DocumentJob updateExtractionAndClassification(
        DocumentJob job,
        TextExtractionResult extractionResult,
        ClassificationResult classificationResult,
        ExtractedFields fields,
        double routingScore
    ) {
        job.setRawText(extractionResult.text());
        job.setTextractConfidence(extractionResult.averageConfidence());
        job.setTotalPages(extractionResult.totalPages());
        job.setDocumentType(classificationResult.documentType());
        job.setConfidence(classificationResult.confidence());
        job.setMatchedKeywords(String.join(", ", classificationResult.matchedKeywords()));
        job.setRoutingScore(routingScore);
        
        if (fields != null) {
            job.setCoverageId(fields.coverageId());
            job.setSpokenKey(fields.spokenKey());
            job.setPolicyNo(fields.policyNo());
            job.setClaimNo(fields.claimNo());
            job.setDateOfService(fields.dateOfService());
        }
        
        return repository.save(job);
    }

    public DocumentJob queueForAi(DocumentJob job, double routingScore, String queueName) {
        job.setRoutingScore(routingScore);
        job.setQueueName(queueName);
        job.setStatus(DocumentStatus.QUEUED_FOR_AI);
        return repository.save(job);
    }

    public DocumentJob updateManualClassification(DocumentJob job, String documentType, String reviewedBy) {
        job.setDocumentType(documentType == null ? null : documentType.trim().toUpperCase());
        job.setConfidence(1.0);
        job.setRoutingScore(1.0);
        job.setReviewedBy(reviewedBy);
        job.setReviewedAt(Instant.now());
        return repository.save(job);
    }

    public DocumentJob markReview(DocumentJob job, double routingScore, String queueName) {
        job.setRoutingScore(routingScore);
        job.setQueueName(queueName);
        job.setStatus(DocumentStatus.REVIEW_REQUIRED);
        return repository.save(job);
    }

    public DocumentJob markException(DocumentJob job, double routingScore, String reason, String queueName) {
        job.setRoutingScore(routingScore);
        job.setQueueName(queueName);
        job.setRejectionReason(reason);
        job.setStatus(DocumentStatus.EXCEPTION);
        return repository.save(job);
    }

    public DocumentJob markFailed(DocumentJob job, String reason) {
        job.setRejectionReason(reason);
        job.setStatus(DocumentStatus.FAILED);
        return repository.save(job);
    }

    public DocumentJob markRejected(DocumentJob job, String reason, String reviewedBy) {
        job.setStatus(DocumentStatus.REJECTED);
        job.setRejectionReason(reason);
        job.setReviewedBy(reviewedBy);
        job.setReviewedAt(Instant.now());
        return repository.save(job);
    }

    public DocumentJob completeJob(DocumentJob job, ExtractedFields fields) {
        if (fields != null) {
            job.setCoverageId(fields.coverageId());
            job.setSpokenKey(fields.spokenKey());
            job.setPolicyNo(fields.policyNo());
            job.setClaimNo(fields.claimNo());
            job.setDateOfService(fields.dateOfService());
        }
        job.setStatus(DocumentStatus.COMPLETED);
        return repository.save(job);
    }

    public Optional<DocumentJob> findById(String jobId) {
        return repository.findById(jobId);
    }

    public List<DocumentJob> findByPacketId(String packetId) {
        return repository.findByPacketId(packetId);
    }

    public Page<DocumentJob> latest(int limit) {
        return repository.findAll(PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    public Page<DocumentJob> reviewQueue(int limit) {
        return repository.findByStatus(
            DocumentStatus.REVIEW_REQUIRED,
            PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
    }
}
