package com.classifier.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.rekognition.RekognitionClient;
import software.amazon.awssdk.services.rekognition.model.DetectTextRequest;
import software.amazon.awssdk.services.rekognition.model.DetectTextResponse;
import software.amazon.awssdk.services.rekognition.model.Image;
import software.amazon.awssdk.services.rekognition.model.TextTypes;

import java.io.IOException;

@Service
@RequiredArgsConstructor
@Slf4j
public class TextExtractionService {

    private final RekognitionClient rekognitionClient;

    @Value("${app.aws.enabled:false}")
    private boolean awsEnabled;

    public String extract(String s3Key, byte[] content) throws IOException {
        if (content == null || content.length == 0) {
            return "";
        }

        if (s3Key != null && s3Key.toLowerCase().endsWith(".pdf")) {
            try (PDDocument doc = PDDocument.load(content)) {
                return new PDFTextStripper().getText(doc);
            }
        }

        if (!awsEnabled) {
            log.info("AWS disabled; skipping Rekognition OCR for {}", s3Key);
            return "";
        }

        DetectTextRequest request = DetectTextRequest.builder()
            .image(Image.builder().bytes(SdkBytes.fromByteArray(content)).build())
            .build();

        DetectTextResponse response = rekognitionClient.detectText(request);
        StringBuilder sb = new StringBuilder();
        response.textDetections().forEach(td -> {
            if (td.type() == TextTypes.LINE) {
                sb.append(td.detectedText()).append(' ');
            }
        });

        return sb.toString().trim();
    }
}
