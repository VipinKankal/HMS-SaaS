package com.hms.modules.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.staff.dto.request.ShiftDefinitionRequest;
import com.hms.modules.staff.dto.request.StaffShiftAssignRequest;
import com.hms.modules.staff.dto.request.StaffShiftUpdateRequest;
import com.hms.modules.staff.dto.response.ShiftDefinitionResponse;
import com.hms.modules.staff.dto.response.StaffShiftResponse;
import com.hms.modules.staff.dto.response.StaffWeekScheduleResponse;
import com.hms.modules.staff.entity.ShiftDefinition;
import com.hms.modules.staff.entity.StaffShift;
import com.hms.modules.staff.repository.ShiftDefinitionRepository;
import com.hms.modules.staff.repository.StaffShiftRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;

/**
 * Branch-scoped duty shift definitions and staff shift assignments. Assignments are validated for
 * branch membership and overlap prevention, computed in the branch's local timezone, and every
 * mutation is audited.
 */
@Service
public class StaffShiftService {

    private static final String AUDIT_MODULE = "STAFF_SHIFT";
    private static final String ENTITY_TYPE = "StaffShift";
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final StaffScopeService scope;
    private final ShiftDefinitionRepository definitionRepository;
    private final StaffShiftRepository shiftRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final UserBranchRepository userBranchRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public StaffShiftService(StaffScopeService scope,
                             ShiftDefinitionRepository definitionRepository,
                             StaffShiftRepository shiftRepository,
                             BranchRepository branchRepository,
                             UserRepository userRepository,
                             UserBranchRepository userBranchRepository,
                             AuthorizationService authorizationService,
                             AuditService auditService) {
        this.scope = scope;
        this.definitionRepository = definitionRepository;
        this.shiftRepository = shiftRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.userBranchRepository = userBranchRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ShiftDefinitionResponse> listDefinitions(UUID branchId) {
        authorizationService.requirePermission("USER_VIEW");
        UUID resolvedBranch = requireBranch(branchId);
        return definitionRepository.findByBranchIdAndStatusOrderByCodeAsc(resolvedBranch,
                        ShiftDefinition.STATUS_ACTIVE).stream()
                .map(StaffShiftService::toDefinitionResponse)
                .toList();
    }

    @Transactional
    public ShiftDefinitionResponse createDefinition(UUID branchId, ShiftDefinitionRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        UUID resolvedBranch = requireBranch(branchId);
        if (definitionRepository.existsByBranchIdAndCode(resolvedBranch,
                request.code().trim().toUpperCase(Locale.ROOT))) {
            throw new ConflictException("SHIFT_CODE_EXISTS", "A shift with this code already exists for the branch");
        }
        Instant now = Instant.now();
        ShiftDefinition definition = new ShiftDefinition();
        definition.setOrganizationId(scope.organizationId());
        definition.setBranchId(resolvedBranch);
        definition.setCode(request.code().trim().toUpperCase(Locale.ROOT));
        definition.setName(request.name().trim());
        definition.setStartTime(request.startTime());
        definition.setEndTime(request.endTime());
        definition.setCrossesMidnight(resolveCrossesMidnight(request));
        definition.setStatus(ShiftDefinition.STATUS_ACTIVE);
        definition.setCreatedAt(now);
        definition.setUpdatedAt(now);
        ShiftDefinition saved = definitionRepository.save(definition);
        audit(saved, "SHIFT_DEFINITION_CREATED");
        return toDefinitionResponse(saved);
    }

    @Transactional
    public ShiftDefinitionResponse updateDefinition(UUID definitionId, ShiftDefinitionRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        ShiftDefinition definition = requireDefinition(definitionId);
        definition.setName(request.name().trim());
        definition.setStartTime(request.startTime());
        definition.setEndTime(request.endTime());
        definition.setCrossesMidnight(resolveCrossesMidnight(request));
        definition.setUpdatedAt(Instant.now());
        ShiftDefinition saved = definitionRepository.save(definition);
        audit(saved, "SHIFT_DEFINITION_UPDATED");
        return toDefinitionResponse(saved);
    }

    @Transactional
    public ShiftDefinitionResponse deactivateDefinition(UUID definitionId) {
        authorizationService.requirePermission("USER_UPDATE");
        ShiftDefinition definition = requireDefinition(definitionId);
        definition.setStatus(ShiftDefinition.STATUS_INACTIVE);
        definition.setUpdatedAt(Instant.now());
        ShiftDefinition saved = definitionRepository.save(definition);
        audit(saved, "SHIFT_DEFINITION_DEACTIVATED");
        return toDefinitionResponse(saved);
    }

    @Transactional
    public StaffShiftResponse assign(UUID branchId, StaffShiftAssignRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        UUID resolvedBranch = requireBranch(branchId);
        User staff = scope.requireStaff(request.userId());
        requireStaffInBranch(staff.getId(), resolvedBranch);
        ShiftDefinition definition = definitionRepository
                .findByIdAndBranchId(request.shiftDefinitionId(), resolvedBranch)
                .orElseThrow(() -> new ResourceNotFoundException("SHIFT_NOT_FOUND",
                        "Shift definition not found for this branch"));
        if (!ShiftDefinition.STATUS_ACTIVE.equals(definition.getStatus())) {
            throw new BusinessValidationException("SHIFT_INACTIVE", "The selected shift is inactive");
        }
        TimeWindow window = window(definition, request.shiftDate());
        requireNoOverlap(staff.getId(), window, null);
        Instant now = Instant.now();
        StaffShift shift = new StaffShift();
        shift.setOrganizationId(staff.getOrganizationId());
        shift.setBranchId(resolvedBranch);
        shift.setUserId(staff.getId());
        shift.setShiftDefinitionId(definition.getId());
        shift.setShiftDate(request.shiftDate());
        shift.setStartAt(window.start());
        shift.setEndAt(window.end());
        shift.setStatus(StaffShift.STATUS_SCHEDULED);
        shift.setNotes(request.notes());
        shift.setCreatedBy(authorizationService.currentUserId());
        shift.setCreatedAt(now);
        shift.setUpdatedAt(now);
        StaffShift saved = shiftRepository.save(shift);
        auditShift(saved, "STAFF_SHIFT_ASSIGNED");
        return toShiftResponse(saved, staff, definition);
    }

    @Transactional
    public StaffShiftResponse update(UUID shiftId, StaffShiftUpdateRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        StaffShift shift = requireShift(shiftId);
        requireStaffInBranch(shift.getUserId(), shift.getBranchId());
        ShiftDefinition definition = definitionRepository
                .findByIdAndBranchId(request.shiftDefinitionId(), shift.getBranchId())
                .orElseThrow(() -> new ResourceNotFoundException("SHIFT_NOT_FOUND",
                        "Shift definition not found for this branch"));
        TimeWindow window = window(definition, request.shiftDate());
        requireNoOverlap(shift.getUserId(), window, shift.getId());
        shift.setShiftDefinitionId(definition.getId());
        shift.setShiftDate(request.shiftDate());
        shift.setStartAt(window.start());
        shift.setEndAt(window.end());
        shift.setNotes(request.notes());
        shift.setUpdatedAt(Instant.now());
        StaffShift saved = shiftRepository.save(shift);
        auditShift(saved, "STAFF_SHIFT_UPDATED");
        User staff = userRepository.findById(saved.getUserId()).orElse(null);
        return toShiftResponse(saved, staff, definition);
    }

    @Transactional
    public StaffShiftResponse cancel(UUID shiftId) {
        authorizationService.requirePermission("USER_UPDATE");
        StaffShift shift = requireShift(shiftId);
        requireStaffInBranch(shift.getUserId(), shift.getBranchId());
        shift.setStatus(StaffShift.STATUS_CANCELLED);
        shift.setUpdatedAt(Instant.now());
        StaffShift saved = shiftRepository.save(shift);
        auditShift(saved, "STAFF_SHIFT_CANCELLED");
        User staff = userRepository.findById(saved.getUserId()).orElse(null);
        ShiftDefinition definition = definitionRepository.findById(saved.getShiftDefinitionId()).orElse(null);
        return toShiftResponse(saved, staff, definition);
    }

    @Transactional(readOnly = true)
    public StaffWeekScheduleResponse weekSchedule(UUID branchId, LocalDate weekStart) {
        authorizationService.requirePermission("USER_VIEW");
        UUID resolvedBranch = requireBranch(branchId);
        LocalDate start = weekStart == null ? LocalDate.now() : weekStart;
        LocalDate end = start.plusDays(6);
        List<StaffShiftResponse> shifts = new ArrayList<>();
        for (StaffShift shift : shiftRepository.findByBranchIdAndShiftDateBetweenOrderByShiftDateAsc(
                resolvedBranch, start, end)) {
            User staff = userRepository.findById(shift.getUserId()).orElse(null);
            ShiftDefinition definition = definitionRepository.findById(shift.getShiftDefinitionId()).orElse(null);
            shifts.add(toShiftResponse(shift, staff, definition));
        }
        return new StaffWeekScheduleResponse(resolvedBranch, start, end, shifts);
    }

    private UUID requireBranch(UUID branchId) {
        List<UUID> scoped = new ArrayList<>(scope.scopedBranchIds());
        if (scoped.isEmpty()) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        if (branchId == null) {
            return scoped.get(0);
        }
        scope.requireBranchInScope(branchId);
        return branchId;
    }

    private ShiftDefinition requireDefinition(UUID definitionId) {
        ShiftDefinition definition = definitionRepository.findById(definitionId)
                .orElseThrow(() -> new ResourceNotFoundException("SHIFT_NOT_FOUND", "Shift definition not found"));
        scope.requireBranchInScope(definition.getBranchId());
        return definition;
    }

    private StaffShift requireShift(UUID shiftId) {
        StaffShift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new ResourceNotFoundException("STAFF_SHIFT_NOT_FOUND",
                        "Shift assignment not found"));
        scope.requireBranchInScope(shift.getBranchId());
        return shift;
    }

    private void requireStaffInBranch(UUID userId, UUID branchId) {
        scope.requireBranchInScope(branchId);
        boolean staffInBranch = userBranchRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE).stream()
                .anyMatch(assignment -> branchId.equals(assignment.getBranchId()));
        if (!staffInBranch) {
            throw new ResourceNotFoundException("USER_NOT_FOUND", "Staff member not found for this branch");
        }
    }

    private void requireNoOverlap(UUID userId, TimeWindow window, UUID ignoreShiftId) {
        boolean overlaps = shiftRepository.findOverlappingForUser(userId, window.start(), window.end()).stream()
                .anyMatch(existing -> ignoreShiftId == null || !existing.getId().equals(ignoreShiftId));
        if (overlaps) {
            throw new ConflictException("SHIFT_OVERLAP", "The staff member already has an overlapping shift");
        }
    }

    private TimeWindow window(ShiftDefinition definition, LocalDate date) {
        ZoneId zone = zone(definition.getBranchId());
        LocalTime startTime = LocalTime.parse(definition.getStartTime());
        LocalTime endTime = LocalTime.parse(definition.getEndTime());
        Instant start = date.atTime(startTime).atZone(zone).toInstant();
        boolean overnight = Boolean.TRUE.equals(definition.getCrossesMidnight()) || !endTime.isAfter(startTime);
        Instant end = (overnight ? date.plusDays(1) : date).atTime(endTime).atZone(zone).toInstant();
        return new TimeWindow(start, end);
    }

    private ZoneId zone(UUID branchId) {
        return branchRepository.findById(branchId)
.map(branch -> branch.getTimezone())
                .filter(value -> value != null && !value.isBlank())
                .map(value -> {
                    try {
                        return ZoneId.of(value);
                    } catch (RuntimeException exception) {
                        return ZoneOffset.UTC;
                    }
                })
                .orElse(ZoneOffset.UTC);
    }

    private static boolean resolveCrossesMidnight(ShiftDefinitionRequest request) {
        if (request.crossesMidnight() != null) {
            return request.crossesMidnight();
        }
        return !LocalTime.parse(request.endTime()).isAfter(LocalTime.parse(request.startTime()));
    }

    private void audit(ShiftDefinition definition, String action) {
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, action, "ShiftDefinition", definition.getId())
                .withOrganization(definition.getOrganizationId()));
    }

    private void auditShift(StaffShift shift, String action) {
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, action, ENTITY_TYPE, shift.getId())
                .withOrganization(shift.getOrganizationId()));
    }

    private static ShiftDefinitionResponse toDefinitionResponse(ShiftDefinition definition) {
        return new ShiftDefinitionResponse(
                definition.getId(),
                definition.getBranchId(),
                definition.getCode(),
                definition.getName(),
                definition.getStartTime(),
                definition.getEndTime(),
                Boolean.TRUE.equals(definition.getCrossesMidnight()),
                definition.getStatus(),
                definition.getCreatedAt(),
                definition.getUpdatedAt());
    }

    private static StaffShiftResponse toShiftResponse(StaffShift shift, User staff, ShiftDefinition definition) {
        String staffName = staff == null ? null
                : (staff.getFirstName() + " " + (staff.getLastName() == null ? "" : staff.getLastName())).trim();
        return new StaffShiftResponse(
                shift.getId(),
                shift.getOrganizationId(),
                shift.getBranchId(),
                shift.getUserId(),
                staffName,
                shift.getShiftDefinitionId(),
                definition == null ? null : definition.getCode(),
                definition == null ? null : definition.getName(),
                shift.getShiftDate(),
                shift.getStartAt(),
                shift.getEndAt(),
                shift.getStatus(),
                shift.getNotes(),
                shift.getCreatedAt(),
                shift.getUpdatedAt());
    }

    private record TimeWindow(Instant start, Instant end) { }
}
