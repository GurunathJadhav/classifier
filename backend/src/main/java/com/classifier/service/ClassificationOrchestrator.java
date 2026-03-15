package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import com.classifier.entity.DocumentJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClassificationOrchestrator {

    private final S3DocumentService s3DocumentService;
    private final TextExtractionService textExtractionService;
    private final DocumentClassifierService classifierService;
    private final DocumentJobService jobService;
    private final ExtractionService extractionService;
    private final ResultService resultService;

    @Async("classificationExecutor")
    public void processAsync(String bucket, String s3Key) {
        String fileName = s3Key == null ? "unknown" : s3Key.substring(s3Key.lastIndexOf('/') + 1);
        DocumentJob job = jobService.createJob(fileName, bucket, s3Key);

        try {
            byte[] content = s3DocumentService.download(bucket, s3Key);
            String text = textExtractionService.extract(s3Key, content);
            jobService.updateRawText(job, text);

            ClassificationResult result = classifierService.classify(text);
            jobService.updateClassification(job, result);

            if ("UNKNOWN".equals(result.documentType())) {
                DocumentJob reviewJob = jobService.markReview(job);
                resultService.buildAndNotify(reviewJob);
                return;
            }

            extractionService.startExtraction(job, text);
        } catch (Exception e) {
            log.error("Failed to process document {}: {}", s3Key, e.getMessage());
            DocumentJob failedJob = jobService.markFailed(job);
            resultService.buildAndNotify(failedJob);
        }
    }
}
