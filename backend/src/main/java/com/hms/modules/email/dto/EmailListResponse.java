package com.hms.modules.email.dto;

import java.util.List;

public record EmailListResponse(List<EmailOutboxResponse> emails, int total) {}
