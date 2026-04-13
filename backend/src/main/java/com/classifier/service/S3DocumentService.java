package com.classifier.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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

    public void upload(String bucket, String key, byte[] content, String contentType) {
        if (!awsEnabled) {
            writeToLocal(key, content);
            return;
        }

        s3Client.putObject(
            PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .build(),
            software.amazon.awssdk.core.sync.RequestBody.fromBytes(content)
        );
    }

    public void copy(String bucket, String sourceKey, String targetKey) {
        if (!awsEnabled) {
            writeToLocal(targetKey, readFromLocal(sourceKey));
            return;
        }

        s3Client.copyObject(CopyObjectRequest.builder()
            .copySource(bucket + "/" + encodeKey(sourceKey))
            .destinationBucket(bucket)
            .destinationKey(targetKey)
            .build());
    }

    public void delete(String bucket, String key) {
        if (!awsEnabled) {
            deleteLocal(key);
            return;
        }

        s3Client.deleteObject(DeleteObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .build());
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

    private void writeToLocal(String key, byte[] content) {
        try {
            Path base = Path.of(localS3Dir).toAbsolutePath();
            Path filePath = base.resolve(key.replace("/", System.getProperty("file.separator"))).normalize();
            if (!filePath.startsWith(base)) {
                throw new IllegalStateException("Invalid local path");
            }
            Files.createDirectories(filePath.getParent());
            Files.write(filePath, content);
        } catch (IOException e) {
            throw new IllegalStateException("Local file write failed", e);
        }
    }

    private void deleteLocal(String key) {
        try {
            Path base = Path.of(localS3Dir).toAbsolutePath();
            Path filePath = base.resolve(key.replace("/", System.getProperty("file.separator"))).normalize();
            if (filePath.startsWith(base)) {
                Files.deleteIfExists(filePath);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Local file delete failed", e);
        }
    }

    private String encodeKey(String key) {
        return URLEncoder.encode(key, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
