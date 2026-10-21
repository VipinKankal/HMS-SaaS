package com.hms.modules.receptionist.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.receptionist.dto.request.ReceptionistTaskCreateRequest;
import com.hms.modules.receptionist.dto.response.ReceptionistTaskResponse;
import com.hms.modules.receptionist.entity.ReceptionistTask;
import com.hms.modules.receptionist.repository.ReceptionistTaskRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ReceptionistTaskService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private final ReceptionistTaskRepository taskRepository;
    private final AuthorizationService authorizationService;

    public ReceptionistTaskService(ReceptionistTaskRepository taskRepository,
                                   AuthorizationService authorizationService) {
        this.taskRepository = taskRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ReceptionistTaskResponse> list(String status, UUID assignedTo, int page, int size) {
        authorizationService.requirePermission("RECEP_TASK_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Page<ReceptionistTask> result;
        if (status != null && !status.isBlank()) {
            result = taskRepository.findByOrganizationIdAndBranchIdAndStatus(
                    orgId, branchId, status, PageRequest.of(page, size));
        } else if (assignedTo != null) {
            result = taskRepository.findByOrganizationIdAndBranchIdAndAssignedTo(
                    orgId, branchId, assignedTo, PageRequest.of(page, size));
        } else {
            result = taskRepository.findByOrganizationIdAndBranchId(
                    orgId, branchId, PageRequest.of(page, size));
        }
        return PageResponse.from(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public ReceptionistTaskResponse get(UUID id) {
        authorizationService.requirePermission("RECEP_TASK_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        ReceptionistTask task = taskRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("TASK_NOT_FOUND", "Task not found"));
        return toResponse(task);
    }

    @Transactional
    public ReceptionistTaskResponse create(ReceptionistTaskCreateRequest request) {
        authorizationService.requirePermission("RECEP_TASK_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Instant now = Instant.now();
        ReceptionistTask entity = new ReceptionistTask();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(orgId);
        entity.setBranchId(branchId);
        entity.setTaskType(request.getTaskType());
        entity.setTitle(request.getTitle());
        entity.setDescription(request.getDescription());
        entity.setPriority(request.getPriority() != null ? request.getPriority() : "NORMAL");
        entity.setAssignedTo(request.getAssignedTo());
        entity.setPatientId(request.getPatientId());
        entity.setAppointmentId(request.getAppointmentId());
        entity.setAdmissionId(request.getAdmissionId());
        entity.setDueAt(request.getDueAt());
        entity.setNotes(request.getNotes());
        entity.setStatus(STATUS_PENDING);
        entity.setCreatedBy(authorizationService.currentUserId());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        ReceptionistTask saved = taskRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public ReceptionistTaskResponse complete(UUID id) {
        authorizationService.requirePermission("RECEP_TASK_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        ReceptionistTask task = taskRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("TASK_NOT_FOUND", "Task not found"));

        if (STATUS_COMPLETED.equals(task.getStatus())) {
            return toResponse(task);
        }

        task.setStatus(STATUS_COMPLETED);
        task.setCompletedAt(Instant.now());
        task.setCompletedBy(authorizationService.currentUserId());
        task.setUpdatedAt(Instant.now());
        ReceptionistTask saved = taskRepository.save(task);
        return toResponse(saved);
    }

    @Transactional
    public ReceptionistTaskResponse cancel(UUID id) {
        authorizationService.requirePermission("RECEP_TASK_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        ReceptionistTask task = taskRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("TASK_NOT_FOUND", "Task not found"));

        if (STATUS_COMPLETED.equals(task.getStatus())) {
            return toResponse(task);
        }

        task.setStatus(STATUS_CANCELLED);
        task.setUpdatedAt(Instant.now());
        ReceptionistTask saved = taskRepository.save(task);
        return toResponse(saved);
    }

    private ReceptionistTaskResponse toResponse(ReceptionistTask entity) {
        ReceptionistTaskResponse r = new ReceptionistTaskResponse();
        r.setId(entity.getId());
        r.setOrganizationId(entity.getOrganizationId());
        r.setBranchId(entity.getBranchId());
        r.setTaskType(entity.getTaskType());
        r.setTitle(entity.getTitle());
        r.setDescription(entity.getDescription());
        r.setStatus(entity.getStatus());
        r.setPriority(entity.getPriority());
        r.setAssignedTo(entity.getAssignedTo());
        r.setPatientId(entity.getPatientId());
        r.setAppointmentId(entity.getAppointmentId());
        r.setAdmissionId(entity.getAdmissionId());
        r.setDueAt(entity.getDueAt());
        r.setCompletedAt(entity.getCompletedAt());
        r.setCompletedBy(entity.getCompletedBy());
        r.setNotes(entity.getNotes());
        r.setCreatedBy(entity.getCreatedBy());
        r.setCreatedAt(entity.getCreatedAt());
        r.setUpdatedAt(entity.getUpdatedAt());
        return r;
    }
}
