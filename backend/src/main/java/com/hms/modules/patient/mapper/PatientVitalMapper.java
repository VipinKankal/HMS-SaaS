package com.hms.modules.patient.mapper;

import com.hms.modules.patient.dto.request.PatientVitalRequest;
import com.hms.modules.patient.dto.response.PatientVitalResponse;
import com.hms.modules.patient.entity.PatientVital;
public final class PatientVitalMapper {

    private PatientVitalMapper() { }

    public static PatientVitalResponse toResponse(PatientVital entity) {
        return new PatientVitalResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getOpdVisitId(),
                entity.getAdmissionId(),
                entity.getRecordedBy(),
                entity.getRecordedAt(),
                entity.getTemperature(),
                entity.getPulseRate(),
                entity.getRespiratoryRate(),
                entity.getSystolicBp(),
                entity.getDiastolicBp(),
                entity.getSpo2(),
                entity.getWeight(),
                entity.getHeight(),
                entity.getNotes(),
                entity.getCreatedAt());
    }

    public static void apply(PatientVital entity, PatientVitalRequest request) {
        entity.setOpdVisitId(request.opdVisitId());
        entity.setAdmissionId(request.admissionId());
        entity.setTemperature(request.temperature());
        entity.setPulseRate(request.pulseRate());
        entity.setRespiratoryRate(request.respiratoryRate());
        entity.setSystolicBp(request.systolicBp());
        entity.setDiastolicBp(request.diastolicBp());
        entity.setSpo2(request.spo2());
        entity.setWeight(request.weight());
        entity.setHeight(request.height());
        entity.setNotes(request.notes());
    }
}
