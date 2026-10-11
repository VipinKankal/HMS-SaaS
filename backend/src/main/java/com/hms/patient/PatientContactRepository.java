package com.hms.patient;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientContactRepository extends JpaRepository<PatientContact, UUID> {
}