package com.hms.modules.clinical.dto.request;

import java.time.LocalDate;
import java.time.LocalTime;

public record ConsultationFollowUpRequest(boolean required, LocalDate date, LocalTime time) { }
