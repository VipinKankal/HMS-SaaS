package com.hms.modules.patientportal;





import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Read-only portal views. No entity is ever exposed to the client.
 */
public final class PortalViews {

    private PortalViews() {
    }

    public record Profile(UUID patientId, String uhid, String firstName, String middleName,
                          String lastName, String dateOfBirth, String status) {
    }

    public record Appointment(UUID id, String appointmentNumber, Instant scheduledStartAt,
                              Instant scheduledEndAt, String status, String reason) {
    }

    public record Visit(UUID id, String visitNumber, String status, Instant checkInAt,
                        Instant completedAt, Instant createdAt) {
    }

    public record Prescription(UUID id, String prescriptionNumber, String status,
                               String notes, Instant prescribedAt) {
    }

    public record LabOrder(UUID id, String orderNumber, String status, String priority,
                           Instant orderedAt) {
    }

    public record Bill(UUID id, String billNumber, String status, BigDecimal grandTotal,
                       BigDecimal paidAmount, BigDecimal outstandingAmount, Instant issuedAt) {
    }

    public record Document(UUID id, String title, String fileName, String mimeType,
                           Long fileSize, String status, Instant createdAt) {
    }
}