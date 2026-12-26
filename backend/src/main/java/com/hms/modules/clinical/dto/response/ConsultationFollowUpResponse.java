package com.hms.modules.clinical.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

public record ConsultationFollowUpResponse(boolean required, LocalDate date, LocalTime time) { }
