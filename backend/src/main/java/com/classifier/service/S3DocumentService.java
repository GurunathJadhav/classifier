package com.classifier.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
@RequiredArgsConstructor
@Slf4j
public class S3DocumentService {

    private final S3Client s3Client;

    @Value("${app.aws.enabled:false}")
    private boolean awsEnabled;

    @Value("${app.local.s3MockDir:./local-s3}")
    private String localS3Dir;

    public byte[] download(String bucket, String key) {
        if (!awsEnabled) {
            return readFromLocal(key);
        }

        GetObjectRequest request = GetObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .build();

        try (ResponseInputStream<GetObjectResponse> stream = s3Client.getObject(request)) {
            return stream.readAllBytes();
        } catch (IOException e) {
            log.error("Failed to download s3://{}/{}", bucket, key, e);
            throw new IllegalStateException("S3 download failed", e);
        }
    }

    private byte[] readFromLocal(String key) {
        try {
            Path base = Path.of(localS3Dir).toAbsolutePath();
            Path filePath = base.resolve(key.replace("/", System.getProperty("file.separator"))).normalize();
            if (!filePath.startsWith(base)) {
                throw new IllegalStateException("Invalid local path");
            }
            if (!Files.exists(filePath)) {
                log.warn("Local mock file not found: {}", filePath);
                return new byte[0];
            }
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            log.error("Failed to read local mock file for key {}", key, e);
            throw new IllegalStateException("Local file read failed", e);
        }
    }
}
