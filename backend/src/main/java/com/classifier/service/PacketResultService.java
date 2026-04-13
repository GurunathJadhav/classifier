package com.classifier.service;

import com.classifier.dto.PacketResult;
import com.classifier.entity.PacketJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PacketResultService {

    public PacketResult build(PacketJob packet) {
        int total = packet.getTotalDocuments() == null ? 0 : packet.getTotalDocuments();
        int completed = packet.getCompletedDocuments() == null ? 0 : packet.getCompletedDocuments();
        int review = packet.getReviewDocuments() == null ? 0 : packet.getReviewDocuments();
        int exception = packet.getExceptionDocuments() == null ? 0 : packet.getExceptionDocuments();
        int failed = packet.getFailedDocuments() == null ? 0 : packet.getFailedDocuments();
        int processing = Math.max(0, total - completed - review - exception - failed);

        return new PacketResult(
            packet.getId(),
            packet.getFileName(),
            packet.getStatus().name(),
            total,
            completed,
            review,
            exception,
            failed,
            processing,
            packet.getS3Bucket(),
            packet.getS3Key(),
            packet.getCreatedAt() == null ? null : packet.getCreatedAt().toString(),
            packet.getUpdatedAt() == null ? null : packet.getUpdatedAt().toString()
        );
    }
}
