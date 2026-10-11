package com.hms.saasbilling;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SaasPaymentRepository extends JpaRepository<SaasPayment, UUID> {
}