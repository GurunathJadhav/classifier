package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import com.classifier.dto.ExtractedFields;
import com.classifier.entity.DocumentJob;
import com.classifier.entity.DocumentStatus;
import com.classifier.repository.DocumentJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentJobService {

    private final DocumentJobRepository repository;

    public DocumentJob createJob(String fileName, String bucket, String key) {
        DocumentJob job = new DocumentJob();
        job.setId(UUID.randomUUID().toString());
        job.setFileName(fileName);
        job.setS3Bucket(bucket);
        job.setS3Key(key);
        job.setStatus(DocumentStatus.IN_PROGRESS);
        return repository.save(job);
    }

    public DocumentJob updateRawText(DocumentJob job, String rawText) {
        job.setRawText(rawText);
        return repository.save(job);
    }

    public DocumentJob updateClassification(DocumentJob job, ClassificationResult result) {
        job.setDocumentType(result.documentType());
        job.setConfidence(result.confidence());
        return repository.save(job);
    }

    public DocumentJob updateManualClassification(DocumentJob job, String documentType, String reviewedBy) {
        job.setDocumentType(documentType == null ? null : documentType.trim().toUpperCase());
        job.setConfidence(1.0);
        job.setReviewedBy(reviewedBy);
        job.setReviewedAt(Instant.now());
        return repository.save(job);
    }

    public DocumentJob markReview(DocumentJob job) {
        job.setStatus(DocumentStatus.REVIEW_REQUIRED);
        return repository.save(job);
    }

    public DocumentJob markFailed(DocumentJob job) {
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

    public DocumentJob markWaitingTextract(DocumentJob job, String textractJobId) {
        job.setStatus(DocumentStatus.WAITING_TEXTRACT);
        job.setTextractJobId(textractJobId);
        return repository.save(job);
    }

    public DocumentJob completeJob(DocumentJob job, ExtractedFields fields) {
        if (fields != null) {
            job.setCoverageId(fields.coverageId());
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

    public Optional<DocumentJob> findByTextractJobId(String textractJobId) {
        return repository.findByTextractJobId(textractJobId);
    }

    public Page<DocumentJob> latest(int limit) {
        return repository.findAll(PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    public Page<DocumentJob> reviewQueue(int limit) {
        return repository.findByStatus(DocumentStatus.REVIEW_REQUIRED,
            PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
    }
}
