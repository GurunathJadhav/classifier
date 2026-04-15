package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import com.classifier.dto.DocumentQueueMessage;
import com.classifier.dto.ExtractedFields;
import com.classifier.dto.TextExtractionResult;
import com.classifier.entity.DocumentJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClassificationOrchestrator {

    private final S3DocumentService s3DocumentService;
    private final TextExtractionService textExtractionService;
    private final DocumentClassifierService classifierService;
    private final FieldParserService fieldParserService;
    private final DocumentJobService jobService;
    private final SqsMessagePublisherService messagePublisherService;
    private final ResultService resultService;

    @Value("${aws.sqs.aiQueueUrl:}")
    private String aiQueueUrl;

    @Value("${aws.sqs.humanQueueUrl:}")
    private String humanQueueUrl;

    @Value("${aws.sqs.exceptionQueueUrl:}")
    private String exceptionQueueUrl;

    @Value("${app.classification.aiThreshold:0.95}")
    private double aiThreshold;

    @Value("${app.classification.humanThreshold:0.90}")
    private double humanThreshold;

    public void processDocument(String jobId) {
        DocumentJob job = jobService.findById(jobId).orElse(null);
        if (job == null) {
            log.warn("Classification message referenced unknown job {}", jobId);
            return;
        }

        try {
            jobService.markClassifying(job, "document-classification");
            byte[] content = s3DocumentService.download(job.getS3Bucket(), job.getS3Key());
            TextExtractionResult extraction = textExtractionService.extract(job.getS3Key(), content);
            ClassificationResult classification = classifierService.classify(extraction.text());
            ExtractedFields fields = fieldParserService.parse(extraction.text(), extraction.queries());
            double normalizedTextract = normalizeConfidence(extraction.averageConfidence());

            double routingScore;
            if ("UNKNOWN".equalsIgnoreCase(classification.documentType())) {
                // UNKNOWN: penalize but still consider textract confidence
                routingScore = normalizedTextract > 0 ? normalizedTextract * 0.55 : 0.0;
            } else {
                // Known type: use classification confidence; textract acts as a floor/ceiling when available
                double classConf = classification.confidence();
                routingScore = normalizedTextract > 0
                    ? (classConf * 0.7 + normalizedTextract * 0.3)
                    : classConf;
            }
            routingScore = Math.min(0.99, routingScore);

            log.info("Job {} classified as {} (classConf={}, textractConf={}, routingScore={})",
                jobId,
                classification.documentType(),
                String.format("%.2f", classification.confidence()),
                String.format("%.2f", normalizedTextract),
                String.format("%.2f", routingScore)
            );

            DocumentJob updated = jobService.updateExtractionAndClassification(job, extraction, classification, fields, routingScore);

            if (routingScore >= aiThreshold) {
                DocumentJob queued = jobService.queueForAi(updated, routingScore, "ai-processing");
                messagePublisherService.publish(
                    aiQueueUrl,
                    new DocumentQueueMessage(queued.getId(), routingScore, "High confidence"),
                    queued.getId()   // MessageGroupId required for FIFO queue
                );
                resultService.buildAndNotify(queued);
                return;
            }

            if (routingScore >= humanThreshold) {
                messagePublisherService.publish(
                    humanQueueUrl,
                    new DocumentQueueMessage(updated.getId(), routingScore, "Human review required"),
                    updated.getId()   // MessageGroupId required for FIFO queue
                );
                resultService.buildAndNotify(updated);
                return;
            }

            messagePublisherService.publish(
                exceptionQueueUrl,
                new DocumentQueueMessage(updated.getId(), routingScore, "Low confidence exception"),
                updated.getId()   // MessageGroupId required for FIFO queue
            );
            resultService.buildAndNotify(updated);
        } catch (Exception e) {
            log.error("Failed to classify document job {}", jobId, e);
            DocumentJob failed = jobService.markFailed(job, "Classification pipeline failed: " + e.getMessage());
            resultService.buildAndNotify(failed);
        }
    }

    private double normalizeConfidence(double value) {
        if (value <= 0) {
            return 0.0;
        }
        return value > 1.0 ? value / 100.0 : value;
    }
}
