package com.hms.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AppointmentTypeRepository extends JpaRepository<AppointmentType, UUID> {
}