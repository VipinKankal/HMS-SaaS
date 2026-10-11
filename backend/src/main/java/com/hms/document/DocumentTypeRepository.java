package com.hms.document;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DocumentTypeRepository extends JpaRepository<DocumentType, UUID> {
}