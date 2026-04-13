package com.classifier.service;

import com.classifier.entity.DocumentJob;
import com.classifier.entity.DocumentStatus;
import com.classifier.entity.PacketJob;
import com.classifier.entity.PacketStatus;
import com.classifier.repository.PacketJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PacketJobService {

    private final PacketJobRepository repository;
    private final DocumentJobService documentJobService;

    public PacketJob createPacket(String fileName, String bucket, String key) {
        PacketJob packet = new PacketJob();
        packet.setId(UUID.randomUUID().toString());
        packet.setFileName(fileName);
        packet.setS3Bucket(bucket);
        packet.setS3Key(key);
        packet.setStatus(PacketStatus.RECEIVED);
        packet.setTotalDocuments(0);
        packet.setCompletedDocuments(0);
        packet.setReviewDocuments(0);
        packet.setExceptionDocuments(0);
        packet.setFailedDocuments(0);
        return repository.save(packet);
    }

    public PacketJob markUnpacking(PacketJob packet) {
        packet.setStatus(PacketStatus.UNPACKING);
        return repository.save(packet);
    }

    public PacketJob markFailed(PacketJob packet) {
        packet.setStatus(PacketStatus.FAILED);
        return repository.save(packet);
    }

    public PacketJob refreshFromDocuments(String packetId) {
        PacketJob packet = repository.findById(packetId).orElseThrow();
        List<DocumentJob> jobs = documentJobService.findByPacketId(packetId);

        int total = jobs.size();
        int completed = countByStatus(jobs, DocumentStatus.COMPLETED);
        int review = countByStatus(jobs, DocumentStatus.REVIEW_REQUIRED);
        int exception = countByStatus(jobs, DocumentStatus.EXCEPTION);
        int failed = countByStatus(jobs, DocumentStatus.FAILED) + countByStatus(jobs, DocumentStatus.REJECTED);
        int processing = Math.max(0, total - completed - review - exception - failed);

        packet.setTotalDocuments(total);
        packet.setCompletedDocuments(completed);
        packet.setReviewDocuments(review);
        packet.setExceptionDocuments(exception);
        packet.setFailedDocuments(failed);

        if (total == 0) {
            packet.setStatus(PacketStatus.UNPACKING);
        } else if (processing > 0) {
            packet.setStatus(PacketStatus.PROCESSING);
        } else if (exception > 0 || failed > 0) {
            packet.setStatus(completed > 0 || review > 0 ? PacketStatus.PARTIAL_FAILURE : PacketStatus.FAILED);
        } else if (review > 0) {
            packet.setStatus(PacketStatus.REVIEW_REQUIRED);
        } else {
            packet.setStatus(PacketStatus.COMPLETED);
        }

        return repository.save(packet);
    }

    public Optional<PacketJob> findById(String packetId) {
        return repository.findById(packetId);
    }

    public Page<PacketJob> latest(int limit) {
        return repository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit));
    }

    private int countByStatus(List<DocumentJob> jobs, DocumentStatus status) {
        return (int) jobs.stream().filter(job -> job.getStatus() == status).count();
    }
}
