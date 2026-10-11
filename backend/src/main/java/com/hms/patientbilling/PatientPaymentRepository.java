package com.hms.patientbilling;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientPaymentRepository extends JpaRepository<PatientPayment, UUID> {
}