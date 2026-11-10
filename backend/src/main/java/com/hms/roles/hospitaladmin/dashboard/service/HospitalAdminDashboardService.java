package com.hms.roles.hospitaladmin.dashboard.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.modules.audit.entity.AuditLog;
import com.hms.modules.audit.repository.AuditLogRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.staff.service.StaffAccessService;
import com.hms.modules.staff.service.StaffScopeService;
import com.hms.roles.hospitaladmin.dashboard.dto.HospitalAdminDashboardResponse;
import com.hms.modules.staff.entity.ShiftDefinition;
import com.hms.modules.staff.entity.StaffDocumentMetadata;
import com.hms.modules.staff.entity.StaffInvitation;
import com.hms.modules.staff.repository.ShiftDefinitionRepository;
import com.hms.modules.staff.repository.StaffDocumentMetadataRepository;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import com.hms.modules.staff.repository.StaffOnboardingChecklistRepository;
import com.hms.modules.staff.repository.StaffShiftRepository;
import com.hms.modules.user.repository.UserRepository;

/**
 * Branch-scoped hospital-admin dashboard aggregates. Counts are derived from
 * authoritative records
 * (users, invitations, documents, checklists and shift assignments) and the
 * recent-activity feed is
 * sourced from the audit log, filtered to the caller's branch scope.
 */
@Service
public class HospitalAdminDashboardService {

        private static final String STATUS_ACTIVE = "ACTIVE";
        private static final int RECENT_ACTIVITY_LIMIT = 10;
        private static final int AUDIT_SCAN_LIMIT = 100;

        private final StaffScopeService scope;
        private final UserRepository userRepository;
        private final StaffInvitationRepository invitationRepository;
        private final StaffDocumentMetadataRepository documentRepository;
        private final StaffOnboardingChecklistRepository checklistRepository;
        private final StaffShiftRepository shiftRepository;
        private final ShiftDefinitionRepository shiftDefinitionRepository;
        private final AuditLogRepository auditLogRepository;
        private final AuthorizationService authorizationService;
        private final UserRoleRepository userRoleRepository;

        public HospitalAdminDashboardService(StaffScopeService scope,
                        UserRepository userRepository,
                        StaffInvitationRepository invitationRepository,
                        StaffDocumentMetadataRepository documentRepository,
                        StaffOnboardingChecklistRepository checklistRepository,
                        StaffShiftRepository shiftRepository,
                        ShiftDefinitionRepository shiftDefinitionRepository,
                        AuditLogRepository auditLogRepository,
                        AuthorizationService authorizationService,
                        UserRoleRepository userRoleRepository) {
                this.scope = scope;
                this.userRepository = userRepository;
                this.invitationRepository = invitationRepository;
                this.documentRepository = documentRepository;
                this.checklistRepository = checklistRepository;
                this.shiftRepository = shiftRepository;
                this.shiftDefinitionRepository = shiftDefinitionRepository;
                this.auditLogRepository = auditLogRepository;
                this.authorizationService = authorizationService;
                this.userRoleRepository = userRoleRepository;
        }

        @Transactional(readOnly = true)
        public HospitalAdminDashboardResponse dashboard() {
                authorizationService.requirePermission("HOSPITAL_ADMIN_DASHBOARD");
                UUID organizationId = scope.organizationId();
                Set<UUID> branches = scope.scopedBranchIds();
                if (branches.isEmpty()) {
                        return new HospitalAdminDashboardResponse(organizationId, List.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0,
                                        List.of(), List.of(), 0, 0, 0, List.of());
                }

                long totalStaff = userRepository.countBranchScoped(organizationId, branches);
                long activeStaff = userRepository.countBranchScopedByStatus(organizationId, branches, STATUS_ACTIVE);
                long activeAccounts = userRepository.countBranchScopedByAccountStatus(organizationId, branches,
                                StaffAccessService.STATUS_ACTIVE);
                long pendingActivation = userRepository.countBranchScopedByAccountStatus(organizationId, branches,
                                StaffAccessService.STATUS_PENDING_ACTIVATION);
                long suspended = userRepository.countBranchScopedByAccountStatus(organizationId, branches,
                                StaffAccessService.STATUS_SUSPENDED);
                long disabled = userRepository.countBranchScopedByAccountStatus(organizationId, branches,
                                StaffAccessService.STATUS_DISABLED);
                long pendingInvitations = invitationRepository.countByBranchIdInAndStatus(branches,
                                StaffInvitation.STATUS_SENT)
                                + invitationRepository.countByBranchIdInAndStatus(branches,
                                                StaffInvitation.STATUS_PENDING);
                long expiredInvitations = invitationRepository.countByBranchIdInAndStatus(branches,
                                StaffInvitation.STATUS_EXPIRED)
                                + invitationRepository.countByBranchIdInAndStatusInAndExpiresAtBefore(branches,
                                                List.of(StaffInvitation.STATUS_PENDING, StaffInvitation.STATUS_SENT),
                                                Instant.now());
                long failedInvitations = invitationRepository.countByBranchIdInAndStatus(branches,
                                StaffInvitation.STATUS_FAILED);
                long pendingDocuments = documentRepository.countByBranchIdInAndVerificationStatus(branches,
                                StaffDocumentMetadata.VERIFICATION_UNVERIFIED);
                long incompleteOnboarding = checklistRepository.countByBranchIdInAndOrientationCompletedFalse(branches);

                return new HospitalAdminDashboardResponse(
                                organizationId,
                                new ArrayList<>(branches),
                                totalStaff,
                                activeStaff,
                                activeAccounts,
                                pendingActivation,
                                suspended,
                                disabled,
                                pendingInvitations,
                                pendingDocuments,
                                incompleteOnboarding,
                                shiftDistribution(branches),
                                recentActivity(organizationId, branches),
                                Math.max(0, totalStaff - activeStaff),
                                expiredInvitations,
                                failedInvitations,
                                roleDistribution(organizationId, branches));
        }

        private List<HospitalAdminDashboardResponse.RoleDistribution> roleDistribution(UUID organizationId,
                        Set<UUID> branches) {
                List<HospitalAdminDashboardResponse.RoleDistribution> distribution = new ArrayList<>();
                for (Object[] row : userRoleRepository.countDistinctStaffByRoleCode(organizationId, branches)) {
                        String roleCode = (String) row[0];
                        long count = ((Number) row[1]).longValue();
                        distribution.add(new HospitalAdminDashboardResponse.RoleDistribution(roleCode, count));
                }
                return distribution;
        }

        private List<HospitalAdminDashboardResponse.ShiftDistribution> shiftDistribution(Set<UUID> branches) {
                List<Object[]> counts = shiftRepository.countByShiftDefinitionForBranches(branches);
                if (counts.isEmpty()) {
                        return List.of();
                }
                Set<UUID> definitionIds = counts.stream()
                                .map(row -> (UUID) row[0]).collect(Collectors.toSet());
                Map<UUID, ShiftDefinition> definitions = shiftDefinitionRepository.findAllById(definitionIds).stream()
                                .collect(Collectors.toMap(definition -> definition.getId(), definition -> definition));
                List<HospitalAdminDashboardResponse.ShiftDistribution> distribution = new ArrayList<>();
                for (Object[] row : counts) {
                        UUID definitionId = (UUID) row[0];
                        long count = ((Number) row[1]).longValue();
                        ShiftDefinition definition = definitions.get(definitionId);
                        distribution.add(new HospitalAdminDashboardResponse.ShiftDistribution(
                                        definition == null ? null : definition.getCode(),
                                        definition == null ? null : definition.getName(),
                                        count));
                }
                return distribution;
        }

        private List<HospitalAdminDashboardResponse.RecentActivity> recentActivity(UUID organizationId,
                        Set<UUID> branches) {
                var pageable = PageRequest.of(0, AUDIT_SCAN_LIMIT, Sort.by(Sort.Direction.DESC,
                                "createdAt"));
                List<HospitalAdminDashboardResponse.RecentActivity> activity = new ArrayList<>();
                for (AuditLog log : auditLogRepository.findByOrganizationId(organizationId, pageable).getContent()) {
                        if (log.getBranchId() != null && !branches.contains(log.getBranchId())) {
                                continue;
                        }
                        activity.add(new HospitalAdminDashboardResponse.RecentActivity(
                                        log.getId(),
                                        log.getAction(),
                                        log.getModule(),
                                        log.getEntityId(),
                                        log.getUserId() == null ? null : log.getUserId().toString(),
                                        log.getBranchId() == null ? null : log.getBranchId().toString(),
                                        log.getCreatedAt() == null ? null : log.getCreatedAt().toString()));
                        if (activity.size() >= RECENT_ACTIVITY_LIMIT) {
                                break;
                        }
                }
                return activity;
        }
}
