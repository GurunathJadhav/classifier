package com.classifier.service;

import com.classifier.dto.ExtractedFields;
import com.classifier.entity.DocumentJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ExtractionService {

    private final FieldParserService fieldParserService;
    private final DocumentJobService jobService;

    public DocumentJob completeFromRawText(DocumentJob job) {
        ExtractedFields fields = fieldParserService.parse(job.getRawText());
        
        String spokenKey = fields.spokenKey() != null ? fields.spokenKey() : job.getSpokenKey();
        String coverageId = fields.coverageId() != null ? fields.coverageId() : job.getCoverageId();

        ExtractedFields merged = new ExtractedFields(
            coverageId, spokenKey, fields.policyNo(), fields.claimNo(), fields.dateOfService()
        );

        return jobService.completeJob(job, merged);
    }
}
