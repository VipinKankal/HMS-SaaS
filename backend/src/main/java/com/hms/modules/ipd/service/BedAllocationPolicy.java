package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import org.springframework.stereotype.Component;
import java.util.*;

/**
 * Additional inventory restrictions, evaluated only inside the privileged
 * assignment workflow.
 */
@Component
public class BedAllocationPolicy {
    private final WardRepository wards;
    private final RoomRepository rooms;
    private final PatientRepository patients;
    private final GenderMasterRepository genders;

    public BedAllocationPolicy(WardRepository wards, RoomRepository rooms, PatientRepository patients,
            GenderMasterRepository genders) {
        this.wards = wards;
        this.rooms = rooms;
        this.patients = patients;
        this.genders = genders;
    }

    public void requireEligible(Admission admission, Bed bed) {
        if (!bed.getActive())
            reject("Inactive beds cannot be assigned");
        Ward ward = bed.getWardId() == null ? null : wards.findById(bed.getWardId()).orElse(null);
        if (ward == null || !"ACTIVE".equals(ward.getStatus()) || !Objects.equals(ward.getBranchId(), bed.getBranchId())
                || !Objects.equals(ward.getOrganizationId(), bed.getOrganizationId()))
            reject("Bed Ward is inactive or inconsistent");
        if (bed.getRoomId() != null) {
            Room room = rooms.findById(bed.getRoomId()).orElse(null);
            if (room == null) {
                reject("Bed Room is inactive or inconsistent");
                return;
            }
            if (!"ACTIVE".equals(room.getStatus()) || !Objects.equals(room.getWardId(), bed.getWardId())
                    || !Objects.equals(room.getBranchId(), bed.getBranchId())
                    || !Objects.equals(room.getOrganizationId(), bed.getOrganizationId()))
                reject("Bed Room is inactive or inconsistent");
            restriction(admission, room.getEligibility());
        }
        restriction(admission, bed.getEligibility());
    }

    private void restriction(Admission admission, String rule) {
        if (rule == null || rule.isBlank() || "ANY".equals(rule))
            return;
        // No approved age threshold or maternity qualification exists in this codebase.
        // Do not infer either from age, sex, notes or a receptionist's input.
        if (!Set.of("MALE", "FEMALE").contains(rule))
            throw new BusinessValidationException("BED_CLINICAL_ELIGIBILITY_REVIEW_REQUIRED",
                    "This restricted bed requires an approved clinical eligibility policy before assignment");
        var patient = admission.getPatientId() == null ? null
                : patients.findById(admission.getPatientId()).orElse(null);
        if (patient == null) {
            reject("Patient eligibility cannot be verified");
            return;
        }
        if (!Objects.equals(patient.getOrganizationId(), admission.getOrganizationId())
                || patient.getGenderId() == null)
            reject("Patient eligibility cannot be verified");
        var gender = genders.findById(patient.getGenderId()).orElse(null);
        if (gender == null || !(rule.equalsIgnoreCase(gender.getCode()) || rule.equalsIgnoreCase(gender.getName())))
            reject("Patient does not meet the configured bed eligibility");
    }

    private static void reject(String message) {
        throw new BusinessValidationException("BED_NOT_ELIGIBLE", message);
    }
}
