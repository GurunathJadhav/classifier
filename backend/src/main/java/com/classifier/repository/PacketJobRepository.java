package com.classifier.repository;

import com.classifier.entity.PacketJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PacketJobRepository extends JpaRepository<PacketJob, String> {
    Page<PacketJob> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
