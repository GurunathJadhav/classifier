package com.classifier.repository;

import com.classifier.entity.DocumentJob;
import com.classifier.entity.DocumentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DocumentJobRepository extends JpaRepository<DocumentJob, String> {
    Page<DocumentJob> findByStatus(DocumentStatus status, Pageable pageable);
    Optional<DocumentJob> findByTextractJobId(String textractJobId);
}
