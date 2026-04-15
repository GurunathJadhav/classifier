package com.classifier.service;

import com.classifier.dto.TextExtractionResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentResponse;
import software.amazon.awssdk.services.textract.model.Block;
import software.amazon.awssdk.services.textract.model.BlockType;
import software.amazon.awssdk.services.textract.model.Document;
import software.amazon.awssdk.services.textract.model.FeatureType;
import software.amazon.awssdk.services.textract.model.QueriesConfig;
import software.amazon.awssdk.services.textract.model.Query;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TextExtractionService {

    private final TextractClient textractClient;

    @Value("${app.aws.enabled:false}")
    private boolean awsEnabled;

    public TextExtractionResult extract(String s3Key, byte[] content) throws IOException {
        if (content == null || content.length == 0) {
            return new TextExtractionResult("", 0.0, 0);
        }

        if (!awsEnabled) {
            return extractLocally(s3Key, content);
        }

        if (s3Key != null && s3Key.toLowerCase().endsWith(".pdf")) {
            return extractPdfWithTextract(content);
        }

        return analyzeImage(content, 1);
    }

    private TextExtractionResult extractLocally(String s3Key, byte[] content) throws IOException {
        if (s3Key != null && s3Key.toLowerCase().endsWith(".pdf")) {
            try (PDDocument doc = PDDocument.load(content)) {
                return new TextExtractionResult(new PDFTextStripper().getText(doc), 0.0, doc.getNumberOfPages());
            }
        }
        return new TextExtractionResult(new String(content, StandardCharsets.UTF_8), 0.0, 1);
    }

    private TextExtractionResult extractPdfWithTextract(byte[] content) throws IOException {
        StringBuilder text = new StringBuilder();
        java.util.Map<String, String> pdfQueries = new java.util.HashMap<>();
        double confidenceSum = 0.0;
        int confidenceCount = 0;
        int pages = 0;

        try (PDDocument document = PDDocument.load(content)) {
            PDFRenderer renderer = new PDFRenderer(document);
            pages = document.getNumberOfPages();

            for (int pageIndex = 0; pageIndex < pages; pageIndex++) {
                BufferedImage image = renderer.renderImageWithDPI(pageIndex, 150, ImageType.RGB);
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                ImageIO.write(image, "png", output);

                TextExtractionResult pageResult = analyzeImage(output.toByteArray(), 1);
                if (!pageResult.text().isBlank()) {
                    text.append(pageResult.text()).append(System.lineSeparator());
                }
                pdfQueries.putAll(pageResult.queries());
                if (pageResult.averageConfidence() > 0) {
                    confidenceSum += pageResult.averageConfidence();
                    confidenceCount++;
                }
            }
        }

        double averageConfidence = confidenceCount == 0 ? 0.0 : confidenceSum / confidenceCount;
        return new TextExtractionResult(text.toString().trim(), averageConfidence, pages, pdfQueries);
    }

    private TextExtractionResult analyzeImage(byte[] bytes, int totalPages) {
        QueriesConfig queriesConfig = QueriesConfig.builder()
            .queries(
                Query.builder().text("What is the alphanumeric spoken key at the top right?").alias("SPOKEN_KEY").build(),
                Query.builder().text("What is the 9-digit coverage id at the top left?").alias("COVERAGE_ID").build(),
                Query.builder().text("What is the policy number?").alias("POLICY_NO").build(),
                Query.builder().text("What is the claim number?").alias("CLAIM_NO").build(),
                Query.builder().text("What is the date of service or DOS?").alias("DATE_OF_SERVICE").build()
            )
            .build();

        AnalyzeDocumentRequest request = AnalyzeDocumentRequest.builder()
            .document(Document.builder().bytes(SdkBytes.fromByteArray(bytes)).build())
            .featureTypes(FeatureType.FORMS, FeatureType.TABLES, FeatureType.QUERIES)
            .queriesConfig(queriesConfig)
            .build();

        AnalyzeDocumentResponse response = textractClient.analyzeDocument(request);
        return mapResponse(response.blocks(), totalPages);
    }

    private TextExtractionResult mapResponse(List<Block> blocks, int totalPages) {
        StringBuilder text = new StringBuilder();
        java.util.Map<String, String> queryAnswers = new java.util.HashMap<>();
        double confidenceSum = 0.0;
        int confidenceCount = 0;

        java.util.Map<String, Block> blockMap = new java.util.HashMap<>();
        for (Block block : blocks) {
            if (block.id() != null) {
                blockMap.put(block.id(), block);
            }
        }

        for (Block block : blocks) {
            if (block.blockTypeAsString().equals("QUERY") && block.query() != null) {
                String alias = block.query().alias();
                if (block.relationships() != null) {
                    for (software.amazon.awssdk.services.textract.model.Relationship rel : block.relationships()) {
                        if ("ANSWER".equals(rel.typeAsString()) && rel.ids() != null) {
                            for (String id : rel.ids()) {
                                Block answerBlock = blockMap.get(id);
                                if (answerBlock != null && answerBlock.text() != null) {
                                    queryAnswers.put(alias, answerBlock.text().trim());
                                }
                            }
                        }
                    }
                }
            }
        }

        for (Block block : blocks) {
            if (block.blockType() == BlockType.LINE && block.text() != null) {
                text.append(block.text()).append(System.lineSeparator());
                if (block.confidence() != null) {
                    confidenceSum += block.confidence();
                    confidenceCount++;
                }
            }
        }

        double averageConfidence = confidenceCount == 0 ? 0.0 : confidenceSum / confidenceCount;
        return new TextExtractionResult(text.toString().trim(), averageConfidence, totalPages, queryAnswers);
    }
}
