package com.hms.modules.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientBillItem;
public interface PatientBillItemRepository extends JpaRepository<PatientBillItem, UUID> {

    List<PatientBillItem> findByPatientBillId(UUID patientBillId);

    @org.springframework.data.jpa.repository.Query("""
            select i.patientBillId, i.totalAmount, b.grandTotal, b.paidAmount
            from PatientBillItem i
            join PatientBill b on i.patientBillId = b.id
            join PatientCharge c on i.patientChargeId = c.id
            where b.organizationId = :org
              and (:branchId is null or b.branchId = :branchId)
              and c.serviceId in :serviceIds
              and b.issuedAt >= :start and b.issuedAt < :end
            """)
    java.util.List<Object[]> findImpactItems(
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId,
            @org.springframework.data.repository.query.Param("serviceIds") java.util.Collection<UUID> serviceIds,
            @org.springframework.data.repository.query.Param("start") java.time.Instant start,
            @org.springframework.data.repository.query.Param("end") java.time.Instant end);
}