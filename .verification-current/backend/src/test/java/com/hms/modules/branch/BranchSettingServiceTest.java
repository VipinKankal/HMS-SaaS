package com.hms.modules.branch;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.modules.branch.dto.request.BranchSettingRequest;
import com.hms.modules.branch.dto.response.BranchSettingResponse;
import com.hms.modules.branch.entity.BranchSetting;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.repository.BranchSettingRepository;
import com.hms.modules.branch.service.BranchSettingService;
import com.hms.common.exception.ResourceNotFoundException;
@ExtendWith(MockitoExtension.class)
class BranchSettingServiceTest {
    @Mock private com.hms.security.TenantAdministrationAccessService access;

    @Mock
    private BranchSettingRepository repository;

    @Mock
    private BranchRepository branchRepository;

    @InjectMocks
    private BranchSettingService service;

    private static BranchSettingRequest request() {
        return new BranchSettingRequest("Main Branch", "https://logo.test", "Asia/Kolkata", "RCPT", "INV");
    }

    @Test
    void updateCreatesSingletonWhenAbsent() throws Exception {
        UUID branchId = UUID.randomUUID();
        when(branchRepository.existsById(branchId)).thenReturn(true);
        when(repository.findByBranchId(branchId)).thenReturn(Optional.empty());
        when(repository.save(any(BranchSetting.class))).thenAnswer(invocation -> {
            BranchSetting entity = invocation.getArgument(0);
            setField(entity, "id", UUID.randomUUID());
            return entity;
        });

        BranchSettingResponse response = service.update(branchId, request());

        assertThat(response.id()).isNotNull();
        assertThat(response.branchId()).isEqualTo(branchId);
        assertThat(response.displayName()).isEqualTo("Main Branch");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void getThrowsNotFoundWhenSettingMissing() {
        UUID branchId = UUID.randomUUID();
        when(branchRepository.existsById(branchId)).thenReturn(true);
        when(repository.findByBranchId(branchId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(branchId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("BRANCH_SETTING_NOT_FOUND"));
    }

    @Test
    void getThrowsNotFoundWhenBranchMissing() {
        UUID branchId = UUID.randomUUID();
        when(branchRepository.existsById(branchId)).thenReturn(false);

        assertThatThrownBy(() -> service.get(branchId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("BRANCH_NOT_FOUND"));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
