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
        return jobService.completeJob(job, fields);
    }
}
