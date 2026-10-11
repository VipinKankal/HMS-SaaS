package com.hms.doctor;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DoctorBlockedSlotRepository extends JpaRepository<DoctorBlockedSlot, UUID> {
}