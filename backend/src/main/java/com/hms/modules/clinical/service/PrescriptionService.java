package com.hms.modules.clinical.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.dto.request.PrescriptionItemRequest;
import com.hms.modules.clinical.dto.request.PrescriptionRequest;
import com.hms.modules.clinical.dto.request.ConsultationMedicineRequest;
import com.hms.modules.clinical.dto.response.ConsultationMedicineResponse;
import com.hms.modules.clinical.dto.response.PrescriptionResponse;
import com.hms.modules.clinical.entity.Prescription;
import com.hms.modules.clinical.entity.PrescriptionItem;
import com.hms.modules.clinical.mapper.PrescriptionItemMapper;
import com.hms.modules.clinical.mapper.PrescriptionMapper;
import com.hms.modules.clinical.repository.PrescriptionItemRepository;
import com.hms.modules.clinical.repository.PrescriptionRepository;
import com.hms.common.exception.ResourceNotFoundException;
@Service
public class PrescriptionService {

    private static final String NOT_FOUND_CODE = "PRESCRIPTION_NOT_FOUND";

    private final PrescriptionRepository repository;
    private final PrescriptionItemRepository itemRepository;
    private final ClinicalAccessService access;
    private final com.hms.modules.opd.service.NumberingService numbering;

    public PrescriptionService(PrescriptionRepository repository, PrescriptionItemRepository itemRepository,
                               ClinicalAccessService access, com.hms.modules.opd.service.NumberingService numbering) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.access = access;
        this.numbering = numbering;
    }

    @Transactional(readOnly = true)
    public List<PrescriptionResponse> listByVisit(UUID opdVisitId) {
        access.requireVisit(opdVisitId, "OPD_VIEW");
        return repository.findByOpdVisitId(opdVisitId).stream()
                .map(p -> PrescriptionMapper.toResponse(p, itemRepository.findByPrescriptionId(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PrescriptionResponse get(UUID id) {
        Prescription prescription = require(id);
        access.requireVisit(prescription.getOpdVisitId(), "OPD_VIEW");
        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(id);
        return PrescriptionMapper.toResponse(prescription, items);
    }

    @Transactional
    public PrescriptionResponse create(UUID opdVisitId, PrescriptionRequest request) {
        var visit = access.requireVisit(opdVisitId, "CONSULTATION_CREATE");
        validateDraftRequest(request);
        Prescription entity = new Prescription();
        entity.setOpdVisitId(opdVisitId);
        PrescriptionMapper.apply(entity, request);
        entity.setPatientId(visit.getPatientId());
        entity.setDoctorId(visit.getDoctorId());
        entity.setPrescriptionNumber(numbering.next("PRESCRIPTION", visit.getOrganizationId(), visit.getBranchId(), "RX-"));
        Instant now = Instant.now();
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("DRAFT");
        }
        entity.setPrescribedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Prescription saved = repository.save(entity);

        if (request.items() != null) {
            for (PrescriptionItemRequest itemReq : request.items()) {
                PrescriptionItem item = new PrescriptionItem();
                item.setPrescriptionId(saved.getId());
                PrescriptionItemMapper.apply(item, itemReq);
                if (item.getCreatedAt() == null) {
                    item.setCreatedAt(now);
                }
                if (item.getUpdatedAt() == null) {
                    item.setUpdatedAt(now);
                }
                itemRepository.save(item);
            }
        }
        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(saved.getId());
        access.audit("PRESCRIPTION_CREATED", "Prescription", saved.getId(), saved.getPatientId(), null, PrescriptionMapper.toResponse(saved, items));
        return PrescriptionMapper.toResponse(saved, items);
    }

    @Transactional
    public List<ConsultationMedicineResponse> saveConsultationMedicines(
            UUID opdVisitId, List<ConsultationMedicineRequest> medicines, boolean complete) {
        var visit = access.requireVisit(opdVisitId,
                complete ? "CONSULTATION_COMPLETE" : "CONSULTATION_CREATE");
        List<ConsultationMedicineRequest> requested = medicines == null ? List.of() : medicines;
        Prescription entity = repository.findByOpdVisitId(opdVisitId).stream()
                .filter(prescription -> "DRAFT".equals(prescription.getStatus()))
                .max(java.util.Comparator.comparing(prescription -> prescription.getPrescribedAt() == null
                        ? Instant.MIN : prescription.getPrescribedAt()))
                .orElse(null);
        if (entity == null && requested.isEmpty()) return List.of();
        if (entity != null) {
            entity = repository.findForUpdate(entity.getId()).orElseThrow(() ->
                    new ResourceNotFoundException(NOT_FOUND_CODE, "Prescription not found"));
            if (!"DRAFT".equals(entity.getStatus())) {
                throw new com.hms.common.exception.InvalidStateTransitionException(
                        "Finalized prescriptions cannot be changed");
            }
        }

        boolean creating = entity == null;
        com.hms.modules.clinical.dto.response.PrescriptionResponse before;
        if (entity == null) {
            before = null;
        } else {
            before = PrescriptionMapper.toResponse(
                    entity,
                    itemRepository.findByPrescriptionId(entity.getId()));
        }
        Instant now = Instant.now();
        if (entity == null) {
            entity = new Prescription();
            entity.setOpdVisitId(opdVisitId);
            entity.setPatientId(visit.getPatientId());
            entity.setDoctorId(visit.getDoctorId());
            entity.setPrescriptionNumber(numbering.next(
                    "PRESCRIPTION", visit.getOrganizationId(), visit.getBranchId(), "RX-"));
            entity.setPrescribedAt(now);
            entity.setCreatedAt(now);
        } else {
            itemRepository.deleteAll(itemRepository.findByPrescriptionId(entity.getId()));
        }
        entity.setStatus(complete
                ? (requested.isEmpty() ? "CANCELLED" : "ACTIVE")
                : "DRAFT");
        entity.setUpdatedAt(now);
        Prescription saved = repository.save(entity);

        List<PrescriptionItem> items = requested.stream().map(medicine -> {
            PrescriptionItem item = new PrescriptionItem();
            item.setPrescriptionId(saved.getId());
            item.setMedicineName(medicine.name().trim());
            item.setDosage(medicine.dose().trim());
            item.setFrequency(medicine.frequency().trim());
            item.setDurationValue(medicine.duration());
            item.setDurationUnit(medicine.durationUnit());
            item.setFoodTiming(medicine.foodTiming());
            item.setQuantity(medicine.quantity());
            item.setInstructions(medicine.notes());
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            return itemRepository.save(item);
        }).toList();
        var after = PrescriptionMapper.toResponse(saved, items);
        access.audit(creating ? "PRESCRIPTION_CREATED" : "PRESCRIPTION_UPDATED",
                "Prescription", saved.getId(), saved.getPatientId(), before, after);
        return items.stream().map(item -> new ConsultationMedicineResponse(
                item.getMedicineName(), item.getDosage(), item.getFrequency(), item.getDurationValue(),
                item.getDurationUnit(), item.getFoodTiming(), item.getInstructions(),
                item.getQuantity())).toList();
    }

    @Transactional(readOnly = true)
    public List<ConsultationMedicineResponse> consultationMedicines(UUID opdVisitId) {
        access.requireVisit(opdVisitId, "OPD_VIEW");
        Prescription latest = repository.findByOpdVisitId(opdVisitId).stream()
                .max(java.util.Comparator.comparing(prescription -> prescription.getPrescribedAt() == null
                        ? Instant.MIN : prescription.getPrescribedAt()))
                .orElse(null);
        if (latest == null || "CANCELLED".equals(latest.getStatus())) return List.of();
        return itemRepository.findByPrescriptionId(latest.getId()).stream()
                .map(item -> new ConsultationMedicineResponse(
                        item.getMedicineName(), item.getDosage(), item.getFrequency(), item.getDurationValue(),
                        item.getDurationUnit(), item.getFoodTiming(), item.getInstructions(),
                        item.getQuantity()))
                .toList();
    }

    @Transactional
    public PrescriptionResponse update(UUID id, PrescriptionRequest request) {
        Prescription entity = requireLocked(id);
        access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_CREATE");
        access.requireDraft(entity.getStatus());
        validateDraftRequest(request);
        var before = PrescriptionMapper.toResponse(entity, itemRepository.findByPrescriptionId(id));
        entity.setNotes(request.notes());
        entity.setStatus("DRAFT");
        if (request.items() != null) {
            itemRepository.deleteAll(itemRepository.findByPrescriptionId(id));
            for (PrescriptionItemRequest itemRequest : request.items()) {
                PrescriptionItem item = new PrescriptionItem();
                item.setPrescriptionId(id);
                PrescriptionItemMapper.apply(item, itemRequest);
                item.setCreatedAt(Instant.now()); item.setUpdatedAt(Instant.now());
                itemRepository.save(item);
            }
        }
        entity.setUpdatedAt(Instant.now());
        Prescription saved = repository.save(entity);
        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(saved.getId());
        access.audit("PRESCRIPTION_UPDATED", "Prescription", id, entity.getPatientId(), before, PrescriptionMapper.toResponse(saved, items));
        return PrescriptionMapper.toResponse(saved, items);
    }

    @Transactional
    public PrescriptionResponse activate(UUID id) {
        Prescription entity = requireLocked(id);
        access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_CREATE");
        access.requireDraft(entity.getStatus());
        if (itemRepository.findByPrescriptionId(id).isEmpty()) throw new com.hms.common.exception.BusinessValidationException("PRESCRIPTION_ITEMS_REQUIRED", "Prescription requires at least one item");
        entity.setStatus("ACTIVE");
        entity.setUpdatedAt(Instant.now());
        access.audit("PRESCRIPTION_ACTIVATED", "Prescription", id, entity.getPatientId(), "DRAFT", "ACTIVE");
        Prescription saved = repository.save(entity);
        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(saved.getId());
        return PrescriptionMapper.toResponse(saved, items);
    }

    @Transactional
    public PrescriptionResponse complete(UUID id) {
        Prescription entity = requireLocked(id);
        access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_COMPLETE");
        if (!"ACTIVE".equals(entity.getStatus())) throw new com.hms.common.exception.InvalidStateTransitionException("Only active prescriptions can be completed");
        entity.setStatus("COMPLETED");
        entity.setUpdatedAt(Instant.now());
        access.audit("PRESCRIPTION_COMPLETED", "Prescription", id, entity.getPatientId(), "ACTIVE", "COMPLETED");
        Prescription saved = repository.save(entity);
        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(saved.getId());
        return PrescriptionMapper.toResponse(saved, items);
    }

    @Transactional
    public PrescriptionResponse cancel(UUID id) {
        Prescription entity = requireLocked(id);
        access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_AMEND");
        if (!java.util.Set.of("DRAFT", "ACTIVE").contains(entity.getStatus())) throw new com.hms.common.exception.InvalidStateTransitionException("Prescription cannot be cancelled in this state");
        entity.setStatus("CANCELLED");
        entity.setUpdatedAt(Instant.now());
        access.audit("PRESCRIPTION_CANCELLED", "Prescription", id, entity.getPatientId(), null, "CANCELLED");
        Prescription saved = repository.save(entity);
        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(saved.getId());
        return PrescriptionMapper.toResponse(saved, items);
    }

    private Prescription require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Prescription not found"));
    }

    private Prescription requireLocked(UUID id) {
        return repository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Prescription not found"));
    }
    private void validateDraftRequest(PrescriptionRequest request) {
        if (request.status() != null && !request.status().isBlank() && !"DRAFT".equals(request.status()))
            throw new com.hms.common.exception.BusinessValidationException("PRESCRIPTION_STATUS_INVALID", "Use lifecycle endpoints to change prescription status");
    }
}
