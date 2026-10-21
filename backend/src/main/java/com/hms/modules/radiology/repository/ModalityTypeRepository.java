package com.hms.modules.radiology.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.modules.radiology.entity.ModalityType;
public interface ModalityTypeRepository extends JpaRepository<ModalityType, UUID> {
}