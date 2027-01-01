package com.hms.modules.doctor.dto.response;

import com.hms.common.response.PageResponse;

public record DoctorPortalDiagnosticsPageResponse(
        PageResponse<DoctorPortalDiagnosticResponse> page,
        boolean resultPermissionGranted
) { }
