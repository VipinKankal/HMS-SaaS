package com.hms.modules.ipd;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.ipd.service.BedAllocationPolicy;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.master.entity.GenderMaster;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
@ExtendWith(MockitoExtension.class)
class BedAllocationPolicyTest {
    @Mock WardRepository wards; @Mock RoomRepository rooms; @Mock PatientRepository patients; @Mock GenderMasterRepository genders;
    @InjectMocks BedAllocationPolicy policy;
    UUID org=UUID.randomUUID(),branch=UUID.randomUUID(),wardId=UUID.randomUUID();
    Admission admission=new Admission(); Bed bed=new Bed();
    @BeforeEach void setup() { admission.setOrganizationId(org); admission.setPatientId(UUID.randomUUID()); bed.setWardId(wardId); bed.setBranchId(branch); bed.setOrganizationId(org); }
    void ward() { Ward w=new Ward();w.setId(wardId);w.setBranchId(branch);w.setOrganizationId(org);w.setStatus("ACTIVE");when(wards.findById(wardId)).thenReturn(Optional.of(w)); }
    void gender(String code) { Patient p=new Patient(); p.setOrganizationId(org);p.setGenderId(UUID.randomUUID());when(patients.findById(admission.getPatientId())).thenReturn(Optional.of(p));GenderMaster g=new GenderMaster();g.setCode(code);when(genders.findById(p.getGenderId())).thenReturn(Optional.of(g)); }
    @Test void anyDirectWardBedDoesNotInventClinicalDecisions() { ward(); policy.requireEligible(admission,bed); verifyNoInteractions(patients,genders); }
    @Test void inactiveBedRejected() { bed.setActive(false); assertThatThrownBy(()->policy.requireEligible(admission,bed)).isInstanceOf(BusinessValidationException.class); }
    @Test void inactiveWardRejected() { ward(); wards.findById(wardId).orElseThrow().setStatus("INACTIVE"); assertThatThrownBy(()->policy.requireEligible(admission,bed)).isInstanceOf(BusinessValidationException.class); }
    @Test void matchingGenderAllowed() { ward();bed.setEligibility("FEMALE");gender("FEMALE");policy.requireEligible(admission,bed); }
    @Test void differentGenderRejected() { ward();bed.setEligibility("MALE");gender("FEMALE");assertThatThrownBy(()->policy.requireEligible(admission,bed)).isInstanceOf(BusinessValidationException.class); }
    @Test void missingPatientEligibilityRejected() { ward();bed.setEligibility("FEMALE");assertThatThrownBy(()->policy.requireEligible(admission,bed)).isInstanceOf(BusinessValidationException.class); }
    @Test void pediatricAndMaternityFailClosedWithoutApprovedClinicalPolicy() { ward();for(String rule:List.of("PEDIATRIC","MATERNITY")){bed.setEligibility(rule);assertThatThrownBy(()->policy.requireEligible(admission,bed)).isInstanceOf(BusinessValidationException.class).hasMessageContaining("approved clinical eligibility");}verifyNoInteractions(patients,genders); }
    @Test void roomRestrictionCannotBeBypassedWithAnyBed() { ward();Room room=new Room();room.setId(UUID.randomUUID());room.setWardId(wardId);room.setOrganizationId(org);room.setBranchId(branch);room.setStatus("ACTIVE");room.setEligibility("FEMALE");bed.setRoomId(room.getId());when(rooms.findById(room.getId())).thenReturn(Optional.of(room));gender("MALE");assertThatThrownBy(()->policy.requireEligible(admission,bed)).isInstanceOf(BusinessValidationException.class); }
}
