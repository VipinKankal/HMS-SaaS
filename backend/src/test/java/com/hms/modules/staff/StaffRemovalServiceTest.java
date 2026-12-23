package com.hms.modules.staff;

import com.hms.modules.staff.dto.request.StaffAccountStatusRequest;
import com.hms.modules.staff.dto.request.StaffProfileUpdateRequest;
import com.hms.modules.staff.dto.request.StaffRemovalRequest;
import com.hms.modules.staff.dto.response.StaffProfileResponse;
import com.hms.modules.staff.service.StaffAccessService;
import com.hms.modules.staff.service.StaffDirectoryService;
import com.hms.modules.staff.service.StaffRemovalService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffRemovalServiceTest {
    @Mock private StaffDirectoryService directoryService;
    @Mock private StaffAccessService accessService;
    @Mock private AuthorizationService authorizationService;

    @Test
    void removalMarksEmploymentInactiveDisablesAccountAndPreservesRecord() {
        UUID staffId = UUID.randomUUID();
        var staff = new StaffProfileResponse(staffId, UUID.randomUUID(), "EMP-1", "Sam", null,
                "Staff", "sam@example.test", null, "+919876543210", "ACTIVE", "ACTIVE", false,
                null, null, List.of(), List.of(), List.of(), null, null, null, null);
        when(directoryService.getProfile(staffId)).thenReturn(staff);
        when(directoryService.updateProfile(any(), any())).thenReturn(staff);

        assertSame(staff, new StaffRemovalService(directoryService, accessService, authorizationService)
                .remove(staffId, new StaffRemovalRequest("Employment ended")));

        ArgumentCaptor<StaffProfileUpdateRequest> profile = ArgumentCaptor.forClass(StaffProfileUpdateRequest.class);
        verify(directoryService).updateProfile(org.mockito.Mockito.eq(staffId), profile.capture());
        org.junit.jupiter.api.Assertions.assertEquals("INACTIVE", profile.getValue().employmentStatus());
        org.junit.jupiter.api.Assertions.assertEquals("Employment ended", profile.getValue().reason());
        ArgumentCaptor<StaffAccountStatusRequest> access = ArgumentCaptor.forClass(StaffAccountStatusRequest.class);
        verify(accessService).updateAccountStatus(org.mockito.Mockito.eq(staffId), access.capture());
        org.junit.jupiter.api.Assertions.assertEquals("DISABLED", access.getValue().status());
        org.junit.jupiter.api.Assertions.assertEquals("Employment ended", access.getValue().reason());
        verify(authorizationService).requirePermission("USER_DISABLE");
        verify(authorizationService).requirePermission("USER_UPDATE");
    }
}
