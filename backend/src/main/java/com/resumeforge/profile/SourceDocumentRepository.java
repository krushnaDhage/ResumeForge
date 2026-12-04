package com.resumeforge.profile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SourceDocumentRepository extends JpaRepository<SourceDocument, Long> {
    List<SourceDocument> findByProfileIdOrderByUploadedAtDesc(Long profileId);
}
