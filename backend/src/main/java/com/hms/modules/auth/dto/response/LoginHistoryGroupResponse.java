package com.hms.modules.auth.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LoginHistoryGroupResponse(String user, String event, long totalAttempts,
                                        Instant lastAttempt, String status, String eventType,
                                        List<LoginHistoryResponse> events) { }
