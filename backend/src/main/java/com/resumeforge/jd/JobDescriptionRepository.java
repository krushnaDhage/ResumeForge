package com.resumeforge.jd;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobDescriptionRepository extends JpaRepository<JobDescription, Long> {
    Optional<JobDescription> findFirstByContentHash(String contentHash);
    List<JobDescription> findAllByOrderByCreatedAtDesc();
}
