package com.classifier.controller;

import com.classifier.entity.DocumentJob;
import com.classifier.service.DocumentJobService;
import com.classifier.service.S3DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
@Slf4j
public class DocumentController {

    private final DocumentJobService jobService;
    private final S3DocumentService s3DocumentService;

    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> fetchContent(@PathVariable("id") String id) {
        var jobOpt = jobService.findById(id);
        if (jobOpt.isEmpty()) {
            return ResponseEntity.<byte[]>notFound().build();
        }

        DocumentJob job = jobOpt.get();
        if (job.getS3Bucket() == null || job.getS3Key() == null) {
            log.warn("Missing S3 location for job {}", id);
            return ResponseEntity.<byte[]>badRequest().build();
        }

        log.info("Fetching document content for job {} from s3://{}/{}", id, job.getS3Bucket(), job.getS3Key());
        byte[] content = s3DocumentService.download(job.getS3Bucket(), job.getS3Key());
        if (content == null || content.length == 0) {
            log.warn("Empty content for job {}", id);
            return ResponseEntity.<byte[]>notFound().build();
        }

        MediaType mediaType = resolveMediaType(job);
        String filename = job.getFileName() == null ? "document" : job.getFileName();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(ContentDisposition.inline().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    private MediaType resolveMediaType(DocumentJob job) {
        String key = job.getS3Key();
        if (key == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return MediaType.APPLICATION_PDF;
        }
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        }
        if (lower.endsWith(".tif") || lower.endsWith(".tiff")) {
            return MediaType.valueOf("image/tiff");
        }
        if (lower.endsWith(".txt")) {
            return MediaType.TEXT_PLAIN;
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
