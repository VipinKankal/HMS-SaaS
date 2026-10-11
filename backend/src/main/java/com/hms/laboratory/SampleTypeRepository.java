package com.hms.laboratory;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SampleTypeRepository extends JpaRepository<SampleType, UUID> {
}