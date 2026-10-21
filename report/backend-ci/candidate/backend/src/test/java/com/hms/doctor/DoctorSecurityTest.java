package com.hms.modules.doctor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.*;
import java.time.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.dto.request.DoctorScheduleRequest;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.repository.DoctorScheduleRepository;
import com.hms.modules.doctor.service.DoctorAccessService;
import com.hms.modules.doctor.service.DoctorScheduleService;
class DoctorSecurityTest {
    final DoctorProfileRepository doctors=mock(DoctorProfileRepository.class);
    final com.hms.modules.user.repository.UserRepository users=mock(com.hms.modules.user.repository.UserRepository.class);
    final UUID organization=UUID.randomUUID(),branch=UUID.randomUUID();
    final DoctorAccessService access=new DoctorAccessService(new AuthorizationService(),doctors,users,mock(com.hms.modules.audit.service.AuditService.class));
    void authenticate() {
        var user=new AuthenticatedUser(UUID.randomUUID(),UUID.randomUUID(),organization,branch,Set.of("DOCTOR"),Set.of("DOCTOR_VIEW","DOCTOR_UPDATE"),0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void foreignDoctorIsHidden() {
        authenticate(); UUID id=UUID.randomUUID(),userId=UUID.randomUUID();
        DoctorProfile doctor=new DoctorProfile(); doctor.setUserId(userId);
        var foreign=org.springframework.beans.BeanUtils.instantiateClass(com.hms.modules.user.entity.User.class); foreign.setOrganizationId(UUID.randomUUID());
        when(doctors.findById(id)).thenReturn(Optional.of(doctor)); when(users.findById(userId)).thenReturn(Optional.of(foreign));
        assertThatThrownBy(() -> access.requireDoctor(id)).isInstanceOf(ResourceNotFoundException.class);
    }
    @Test void foreignBranchIsHidden() {
        authenticate(); assertThatThrownBy(() -> access.requireBranch(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
    }
    @Test void invertedScheduleAndInvalidWeekdayAreRejected() {
        var service=new DoctorScheduleService(mock(DoctorScheduleRepository.class),doctors,mock(DoctorAccessService.class));
        var request=new DoctorScheduleRequest(branch,UUID.randomUUID(),(short)8,LocalTime.of(17,0),LocalTime.of(9,0),30,LocalDate.now(),null,"ACTIVE");
        assertThatThrownBy(() -> service.create(UUID.randomUUID(),request)).isInstanceOf(BusinessValidationException.class);
    }
}
