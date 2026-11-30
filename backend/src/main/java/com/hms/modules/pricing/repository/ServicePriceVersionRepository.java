package com.hms.modules.pricing.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.pricing.entity.ServicePriceVersion;

public interface ServicePriceVersionRepository extends JpaRepository<ServicePriceVersion, UUID> {

    long countByOrganizationIdAndServiceKindAndServiceId(UUID organizationId, String serviceKind, UUID serviceId);

    @Query(value = """
            select count(*) from service_price_versions
            where organization_id = :organizationId
              and service_kind in ('IPD_ROOM', 'IPD_BED')
              and ipd_category_pricing = true
              and ipd_pricing_category_key like concat('%:', cast(:wardId as varchar), ':%')
            """, nativeQuery = true)
    long countIpdCategoryPricingByWardId(@Param("organizationId") UUID organizationId,
                                         @Param("wardId") UUID wardId);

    @Query("""
            select v from ServicePriceVersion v
            where v.organizationId = :org
              and (:kind is null or v.serviceKind = :kind)
            order by v.createdAt desc
            """)
    List<ServicePriceVersion> findByOrganization(@Param("org") UUID org,
                                                 @Param("kind") String kind);

    @Query("""
            select v from ServicePriceVersion v
            where v.organizationId = :org
              and v.serviceKind = :kind
              and v.serviceId = :serviceId
              and (:branchId is null or v.branchId = :branchId)
            order by v.effectiveFrom desc
            """)
    List<ServicePriceVersion> findByService(@Param("org") UUID org,
                                            @Param("kind") String kind,
                                            @Param("serviceId") UUID serviceId,
                                            @Param("branchId") UUID branchId);

    @Query("""
            select v from ServicePriceVersion v
            where v.serviceKind = :kind
              and v.serviceId = :serviceId
              and (:branchId is null or v.branchId = :branchId)
              and v.status = :status
            """)
    List<ServicePriceVersion> findByServiceAndStatus(@Param("kind") String kind,
                                                     @Param("serviceId") UUID serviceId,
                                                     @Param("branchId") UUID branchId,
                                                     @Param("status") String status);

    Optional<ServicePriceVersion> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("""
            select v from ServicePriceVersion v
            where v.organizationId = :org
              and (:kind is null or v.serviceKind = :kind)
              and (:serviceId is null or v.serviceId = :serviceId)
              and (:branchId is null or v.branchId = :branchId)
              and (:status is null or v.status = :status)
            order by v.effectiveFrom desc, v.createdAt desc
            """)
    java.util.List<ServicePriceVersion> findVersions(@Param("org") UUID org,
                                                      @Param("kind") String kind,
                                                      @Param("serviceId") UUID serviceId,
                                                      @Param("branchId") UUID branchId,
                                                      @Param("status") String status);

    @Query("""
            select v from ServicePriceVersion v
            where v.organizationId = :org
              and v.status = :status
              and v.effectiveFrom <= :now
            """)
    List<ServicePriceVersion> findDue(@Param("org") UUID org,
                                      @Param("status") String status,
                                      @Param("now") Instant now);

    @Query("""
            select v from ServicePriceVersion v
            where v.serviceKind = :kind
              and v.serviceId = :serviceId
              and v.status = :status
              and ((:appointmentTypeId is null and v.appointmentTypeId is null)
                   or v.appointmentTypeId = :appointmentTypeId)
              and (:branchId is null or v.branchId = :branchId)
            """)
    Optional<ServicePriceVersion> findActive(@Param("kind") String kind,
                                             @Param("serviceId") UUID serviceId,
                                             @Param("appointmentTypeId") UUID appointmentTypeId,
                                             @Param("branchId") UUID branchId,
                                             @Param("status") String status);

    @Query("""
            select v from ServicePriceVersion v
            where v.organizationId = :org
              and v.serviceKind = :kind
              and v.serviceId = :serviceId
              and v.status = :status
              and ((:appointmentTypeId is null and v.appointmentTypeId is null)
                   or v.appointmentTypeId = :appointmentTypeId)
              and v.branchId = :branchId
              and v.effectiveFrom <= :effectiveFrom
            order by v.effectiveFrom asc
            """)
    List<ServicePriceVersion> findScheduledConflicts(@Param("org") UUID organizationId,
                                                     @Param("kind") String kind,
                                                     @Param("serviceId") UUID serviceId,
                                                     @Param("appointmentTypeId") UUID appointmentTypeId,
                                                     @Param("branchId") UUID branchId,
                                                     @Param("status") String status,
                                                     @Param("effectiveFrom") Instant effectiveFrom);
}
