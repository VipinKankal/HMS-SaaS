package com.hms.modules.document.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.document.entity.DocumentVersion;
public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, UUID> {

    Optional<DocumentVersion> findFirstByDocumentIdOrderByVersionNumberDesc(UUID documentId);

    List<DocumentVersion> findByDocumentIdOrderByVersionNumberAsc(UUID documentId);
}
