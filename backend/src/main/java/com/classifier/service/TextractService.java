package com.classifier.service;

import com.classifier.dto.ExtractedFields;
import com.classifier.entity.DocumentJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentResponse;
import software.amazon.awssdk.services.textract.model.Block;
import software.amazon.awssdk.services.textract.model.BlockType;
import software.amazon.awssdk.services.textract.model.Document;
import software.amazon.awssdk.services.textract.model.DocumentLocation;
import software.amazon.awssdk.services.textract.model.FeatureType;
import software.amazon.awssdk.services.textract.model.GetDocumentAnalysisRequest;
import software.amazon.awssdk.services.textract.model.GetDocumentAnalysisResponse;
import software.amazon.awssdk.services.textract.model.NotificationChannel;
import software.amazon.awssdk.services.textract.model.S3Object;
import software.amazon.awssdk.services.textract.model.StartDocumentAnalysisRequest;
import software.amazon.awssdk.services.textract.model.StartDocumentAnalysisResponse;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TextractService {

    private final TextractClient textractClient;
    private final FieldParserService fieldParserService;
    private final DocumentJobService jobService;
    private final ResultService resultService;

    @Value("${aws.textract.callbackTopicArn}")
    private String callbackTopicArn;

    @Value("${aws.textract.roleArn}")
    private String roleArn;

    public String startAnalysis(DocumentJob job) {
        log.info("Starting Textract async for job {} s3://{}/{} topicArn={} roleArn={}",
            job.getId(),
            job.getS3Bucket(),
            job.getS3Key(),
            callbackTopicArn,
            roleArn
        );
        StartDocumentAnalysisRequest request = StartDocumentAnalysisRequest.builder()
            .documentLocation(DocumentLocation.builder()
                .s3Object(S3Object.builder()
                    .bucket(job.getS3Bucket())
                    .name(job.getS3Key())
                    .build())
                .build())
            .notificationChannel(NotificationChannel.builder()
                .snsTopicArn(callbackTopicArn)
                .roleArn(roleArn)
                .build())
            .featureTypes(FeatureType.FORMS, FeatureType.TABLES)
            .clientRequestToken(job.getId())
            .build();

        StartDocumentAnalysisResponse response = textractClient.startDocumentAnalysis(request);
        return response.jobId();
    }

    public boolean shouldUseSync(DocumentJob job) {
        String key = job.getS3Key();
        if (key == null) {
            return false;
        }
        String lower = key.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png");
    }

    public ExtractedFields analyzeDocumentSync(DocumentJob job) {
        log.info("Starting Textract sync analyzeDocument for job {} s3://{}/{}",
            job.getId(),
            job.getS3Bucket(),
            job.getS3Key()
        );
        AnalyzeDocumentRequest request = AnalyzeDocumentRequest.builder()
            .document(Document.builder()
                .s3Object(S3Object.builder()
                    .bucket(job.getS3Bucket())
                    .name(job.getS3Key())
                    .build())
                .build())
            .featureTypes(FeatureType.FORMS, FeatureType.TABLES)
            .build();

        AnalyzeDocumentResponse response = textractClient.analyzeDocument(request);
        String text = extractText(response.blocks());
        return fieldParserService.parse(text);
    }

    public void handleCallback(String textractJobId) {
        jobService.findByTextractJobId(textractJobId).ifPresentOrElse(job -> {
            String text = fetchText(textractJobId);
            ExtractedFields fields = fieldParserService.parse(text);
            DocumentJob completed = jobService.completeJob(job, fields);
            resultService.buildAndNotify(completed);
        }, () -> log.warn("No job found for Textract jobId {}", textractJobId));
    }

    private String fetchText(String textractJobId) {
        StringBuilder sb = new StringBuilder();
        String nextToken = null;

        do {
            GetDocumentAnalysisRequest request = GetDocumentAnalysisRequest.builder()
                .jobId(textractJobId)
                .nextToken(nextToken)
                .build();

            GetDocumentAnalysisResponse response = textractClient.getDocumentAnalysis(request);
            sb.append(extractText(response.blocks()));
            nextToken = response.nextToken();
        } while (nextToken != null && !nextToken.isBlank());

        return sb.toString().trim();
    }

    private String extractText(List<Block> blocks) {
        if (blocks == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Block block : blocks) {
            if (block.blockType() == BlockType.LINE && block.text() != null) {
                sb.append(block.text()).append(' ');
            }
        }
        return sb.toString();
    }
}
