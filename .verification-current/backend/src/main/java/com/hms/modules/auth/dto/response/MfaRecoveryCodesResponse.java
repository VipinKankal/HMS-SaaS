package com.hms.modules.auth.dto.response;

import java.util.List;

public record MfaRecoveryCodesResponse(
        List<String> codes
) {
    @Override public String toString() { return "MfaRecoveryCodesResponse[redacted]"; }
}