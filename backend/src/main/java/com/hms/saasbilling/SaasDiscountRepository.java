package com.hms.saasbilling;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SaasDiscountRepository extends JpaRepository<SaasDiscount, UUID> {
}