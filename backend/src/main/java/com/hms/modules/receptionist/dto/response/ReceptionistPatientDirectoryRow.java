package com.hms.modules.receptionist.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record ReceptionistPatientDirectoryRow(
        UUID id,
        String uhid,
        String firstName,
        String middleName,
        String lastName,
        LocalDate dateOfBirth,
        UUID genderId,
        String phone,
        String status
) { }
