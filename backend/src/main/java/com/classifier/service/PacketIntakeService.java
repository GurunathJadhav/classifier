package com.classifier.service;

import com.classifier.dto.DocumentQueueMessage;
import com.classifier.entity.PacketJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class PacketIntakeService {

    private final S3DocumentService s3DocumentService;
    private final PacketJobService packetJobService;
    private final DocumentJobService documentJobService;
    private final SqsMessagePublisherService messagePublisherService;
    private final ResultService resultService;

    @Value("${aws.sqs.classificationQueueUrl:}")
    private String classificationQueueUrl;

    public void processIncomingPacket(String bucket, String key) {
        String fileName = key == null ? "packet.zip" : key.substring(key.lastIndexOf('/') + 1);
        PacketJob packet = packetJobService.createPacket(fileName, bucket, key);
        packetJobService.markUnpacking(packet);

        try {
            byte[] zipBytes = s3DocumentService.download(bucket, key);
            int pdfCount = unpackAndQueueDocuments(packet, bucket, zipBytes);
            if (pdfCount == 0) {
                movePacket(bucket, key, "error/packets/" + packet.getId() + "/" + fileName);
                packetJobService.markFailed(packet);
                return;
            }

            movePacket(bucket, key, "processed/packets/" + packet.getId() + "/packet.zip");
            packetJobService.refreshFromDocuments(packet.getId());
        } catch (Exception e) {
            log.error("Failed to process incoming packet s3://{}/{}", bucket, key, e);
            movePacketQuietly(bucket, key, "error/packets/" + packet.getId() + "/" + fileName);
            packetJobService.markFailed(packet);
        }
    }

    private int unpackAndQueueDocuments(PacketJob packet, String bucket, byte[] zipBytes) throws IOException {
        int pdfCount = 0;
        try (ZipInputStream zis = new ZipInputStream(new java.io.ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String lowerName = entry.getName().toLowerCase();
                if (entry.isDirectory() || !(lowerName.endsWith(".pdf") || lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg"))) {
                    continue;
                }

                String safeName = sanitizeFileName(entry.getName(), pdfCount);
                byte[] fileBytes = readAllBytes(zis);
                String targetKey = "processed/packets/" + packet.getId() + "/documents/" + safeName;
                
                String mimeType = "application/pdf";
                if (lowerName.endsWith(".png")) mimeType = "image/png";
                else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) mimeType = "image/jpeg";
                
                s3DocumentService.upload(bucket, targetKey, fileBytes, mimeType);

                var job = documentJobService.createJob(
                    packet.getId(),
                    packet.getFileName(),
                    safeName,
                    bucket,
                    targetKey,
                    "document-classification"
                );
                messagePublisherService.publish(
                    classificationQueueUrl,
                    new DocumentQueueMessage(job.getId(), 0.0, "Queued from packet intake"),
                    job.getId()   // MessageGroupId required for FIFO queue
                );
                
                // Notify frontend immediately that job is starting
                resultService.buildAndNotify(job);
                
                pdfCount++;
            }
        }
        return pdfCount;
    }

    private byte[] readAllBytes(InputStream stream) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        stream.transferTo(output);
        return output.toByteArray();
    }

    private String sanitizeFileName(String originalName, int index) {
        String baseName = originalName.replace("\\", "/");
        baseName = baseName.substring(baseName.lastIndexOf('/') + 1);
        baseName = baseName.replaceAll("[^A-Za-z0-9._-]", "_");
        if (baseName.isBlank()) {
            return "document-" + index + ".pdf";
        }
        return baseName;
    }

    private void movePacket(String bucket, String sourceKey, String targetKey) {
        s3DocumentService.copy(bucket, sourceKey, targetKey);
        s3DocumentService.delete(bucket, sourceKey);
    }

    private void movePacketQuietly(String bucket, String sourceKey, String targetKey) {
        try {
            movePacket(bucket, sourceKey, targetKey);
        } catch (Exception ignored) {
            log.warn("Failed to move packet {} to {}", sourceKey, targetKey);
        }
    }
}
