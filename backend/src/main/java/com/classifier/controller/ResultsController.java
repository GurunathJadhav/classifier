package com.classifier.controller;

import com.classifier.dto.DocumentResult;
import com.classifier.dto.ManualApprovalRequest;
import com.classifier.dto.ManualRejectionRequest;
import com.classifier.dto.PacketResult;
import com.classifier.dto.QueueStatus;
import com.classifier.entity.DocumentJob;
import com.classifier.entity.DocumentStatus;
import com.classifier.service.DocumentJobService;
import com.classifier.service.ExtractionService;
import com.classifier.service.PacketJobService;
import com.classifier.service.PacketResultService;
import com.classifier.service.QueueMetricsService;
import com.classifier.service.ResultService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ResultsController {

    private static final int MAX_REASON_LENGTH = 2000;
    private static final int MIN_REASON_LENGTH = 5;

    private final DocumentJobService jobService;
    private final PacketJobService packetJobService;
    private final PacketResultService packetResultService;
    private final QueueMetricsService queueMetricsService;
    private final ResultService resultService;
    private final ExtractionService extractionService;

    @GetMapping("/results")
    public List<DocumentResult> latestResults(@RequestParam(name = "limit", defaultValue = "50") int limit) {
        Page<DocumentJob> page = jobService.latest(limit);
        return page.stream().map(resultService::build).toList();
    }

    @GetMapping("/results/{id}")
    public ResponseEntity<DocumentResult> getResult(@PathVariable("id") String id) {
        return jobService.findById(id)
            .map(resultService::build)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/review-queue")
    public List<DocumentResult> reviewQueue(@RequestParam(name = "limit", defaultValue = "50") int limit) {
        Page<DocumentJob> page = jobService.reviewQueue(limit);
        return page.stream().map(resultService::build).toList();
    }

    @GetMapping("/packets")
    public List<PacketResult> latestPackets(@RequestParam(name = "limit", defaultValue = "20") int limit) {
        return packetJobService.latest(limit).stream().map(packetResultService::build).toList();
    }

    @GetMapping("/queues")
    public List<QueueStatus> queueSnapshot() {
        return queueMetricsService.snapshot();
    }

    @PostMapping("/review-queue/{id}/approve")
    public ResponseEntity<DocumentResult> approveReview(
        @PathVariable("id") String id,
        @RequestBody ManualApprovalRequest request
    ) {
        return jobService.findById(id)
            .map(job -> {
                if (job.getStatus() != DocumentStatus.REVIEW_REQUIRED) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(resultService.build(job));
                }

                String docType = request == null ? null : request.documentType();
                if (docType == null || docType.isBlank()) {
                    throw new IllegalArgumentException("documentType is required");
                }

                String reviewer = normalizeReviewer(request == null ? null : request.reviewedBy());
                DocumentJob updated = jobService.updateManualClassification(job, docType, reviewer);
                DocumentJob completed = extractionService.completeFromRawText(updated);
                return ResponseEntity.ok(resultService.buildAndNotify(completed));
            })
            .orElseGet(() -> ResponseEntity.<DocumentResult>notFound().build());
    }

    @PostMapping("/review-queue/{id}/reject")
    public ResponseEntity<DocumentResult> rejectReview(
        @PathVariable("id") String id,
        @RequestBody ManualRejectionRequest request
    ) {
        return jobService.findById(id)
            .map(job -> {
                if (job.getStatus() != DocumentStatus.REVIEW_REQUIRED) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(resultService.build(job));
                }
                String reason = request == null ? null : request.reason();
                if (reason == null || reason.isBlank()) {
                    throw new IllegalArgumentException("reason is required");
                }
                String trimmedReason = reason.trim();
                if (trimmedReason.length() < MIN_REASON_LENGTH || trimmedReason.length() > MAX_REASON_LENGTH) {
                    throw new IllegalArgumentException(
                        "reason must be between " + MIN_REASON_LENGTH + " and " + MAX_REASON_LENGTH + " characters"
                    );
                }
                String reviewer = normalizeReviewer(request == null ? null : request.reviewedBy());
                DocumentJob rejected = jobService.markRejected(job, trimmedReason, reviewer);
                return ResponseEntity.ok(resultService.buildAndNotify(rejected));
            })
            .orElseGet(() -> ResponseEntity.<DocumentResult>notFound().build());
    }

    private String normalizeReviewer(String reviewer) {
        if (reviewer == null || reviewer.isBlank()) {
            return "manual";
        }
        String trimmed = reviewer.trim();
        return trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
    }
}
