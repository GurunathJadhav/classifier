package com.classifier.service;

import com.classifier.dto.DocumentResult;
import com.classifier.dto.ExtractedFields;
import com.classifier.dto.PolicyData;
import com.classifier.entity.DocumentJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResultService {

    private final PolicyLookupService policyLookupService;
    private final NotificationService notificationService;
    private final PacketJobService packetJobService;

    public DocumentResult build(DocumentJob job) {
        ExtractedFields fields = new ExtractedFields(
            job.getCoverageId(),
            job.getSpokenKey(),
            job.getPolicyNo(),
            job.getClaimNo(),
            job.getDateOfService()
        );

        PolicyData policyData = null;
        try {
            policyData = policyLookupService.lookupByCoverageId(job.getCoverageId());
        } catch (Exception e) {
            log.warn("Policy lookup failed for job {} coverageId {}", job.getId(), job.getCoverageId(), e);
        }

        return new DocumentResult(
            job.getId(),
            job.getPacketId(),
            job.getPacketName(),
            job.getFileName(),
            job.getDocumentType(),
            job.getConfidence() == null ? 0.0 : job.getConfidence(),
            job.getTextractConfidence() == null ? 0.0 : job.getTextractConfidence(),
            job.getRoutingScore() == null ? 0.0 : job.getRoutingScore(),
            job.getTotalPages() == null ? 0 : job.getTotalPages(),
            job.getQueueName(),
            job.getMatchedKeywords(),
            job.getStatus().name(),
            job.getRejectionReason(),
            job.getReviewedBy(),
            job.getReviewedAt() == null ? null : job.getReviewedAt().toString(),
            fields,
            policyData,
            job.getRawText(),
            job.getS3Bucket(),
            job.getS3Key(),
            job.getCreatedAt() == null ? null : job.getCreatedAt().toString(),
            job.getUpdatedAt() == null ? null : job.getUpdatedAt().toString()
        );
    }

    public DocumentResult buildAndNotify(DocumentJob job) {
        if (job.getPacketId() != null && !job.getPacketId().isBlank()) {
            packetJobService.refreshFromDocuments(job.getPacketId());
        }
        DocumentResult result = build(job);
        notificationService.pushResult(result);
        return result;
    }
}
