package com.hms.ipd;

final class BedAssignmentMapper {

    private BedAssignmentMapper() { }

    static BedAssignmentResponse toResponse(BedAssignment entity) {
        return new BedAssignmentResponse(
                entity.getId(),
                entity.getAdmissionId(),
                entity.getBedId(),
                entity.getAssignedAt(),
                entity.getReleasedAt(),
                entity.getStatus(),
                entity.getAssignedBy(),
                entity.getReleaseReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
