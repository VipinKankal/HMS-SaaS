package com.hms.modules.doctor.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

import com.hms.modules.doctor.entity.DoctorFee;
public interface DoctorFeeRepository extends JpaRepository<DoctorFee, UUID> {

    Page<DoctorFee> findByDoctorId(UUID doctorId, Pageable pageable);

    List<DoctorFee> findByDoctorId(UUID doctorId);
    org.springframework.data.domain.Page<DoctorFee> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId, org.springframework.data.domain.Pageable pageable);
    java.util.List<DoctorFee> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId);

    java.util.Optional<DoctorFee> findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrderByEffectiveFromDesc(
            UUID doctorId, UUID branchId);

    java.util.Optional<DoctorFee> findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdOrderByEffectiveFromDesc(
            UUID doctorId, UUID branchId, UUID appointmentTypeId);

    /**
     * Resolves the fee that is live at a branch.  A fee configured for an
     * appointment type takes precedence over that doctor's branch default.
     */
    @Query("""
            select f from DoctorFee f
            where f.doctorId = :doctorId
              and f.branchId = :branchId
              and f.status = 'ACTIVE'
              and f.fee is not null
              and (f.effectiveFrom is null or f.effectiveFrom <= :at)
              and (f.effectiveTo is null or f.effectiveTo > :at)
              and (f.appointmentTypeId = :appointmentTypeId or f.appointmentTypeId is null)
            order by case when f.appointmentTypeId = :appointmentTypeId then 0 else 1 end,
                     f.effectiveFrom desc
            """)
    List<DoctorFee> findCurrentForReception(@Param("doctorId") UUID doctorId,
                                             @Param("branchId") UUID branchId,
                                             @Param("appointmentTypeId") UUID appointmentTypeId,
                                             @Param("at") java.time.Instant at,
                                             Pageable pageable);
}
