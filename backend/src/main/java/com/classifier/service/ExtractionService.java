package com.classifier.service;

import com.classifier.dto.ExtractedFields;
import com.classifier.entity.DocumentJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExtractionService {

    private final FieldParserService fieldParserService;
    private final TextractService textractService;
    private final DocumentJobService jobService;
    private final ResultService resultService;

    @Value("${app.aws.enabled:false}")
    private boolean awsEnabled;

    public void startExtraction(DocumentJob job, String rawText) {
        if (!awsEnabled) {
            ExtractedFields fields = fieldParserService.parse(rawText);
            DocumentJob completed = jobService.completeJob(job, fields);
            resultService.buildAndNotify(completed);
            return;
        }

        try {
            if (textractService.shouldUseSync(job)) {
                ExtractedFields fields = textractService.analyzeDocumentSync(job);
                DocumentJob completed = jobService.completeJob(job, fields);
                resultService.buildAndNotify(completed);
                return;
            }
            String textractJobId = textractService.startAnalysis(job);
            jobService.markWaitingTextract(job, textractJobId);
        } catch (Exception e) {
            log.error("Textract start failed for job {}", job.getId(), e);
            jobService.markFailed(job);
        }
    }
}
