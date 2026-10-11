package com.hms.clinical;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ClinicalNoteRepository extends JpaRepository<ClinicalNote, UUID> {
}