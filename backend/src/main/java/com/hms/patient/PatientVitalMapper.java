package com.hms.patient;

final class PatientVitalMapper {

    private PatientVitalMapper() { }

    static PatientVitalResponse toResponse(PatientVital entity) {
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

    static void apply(PatientVital entity, PatientVitalRequest request) {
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
