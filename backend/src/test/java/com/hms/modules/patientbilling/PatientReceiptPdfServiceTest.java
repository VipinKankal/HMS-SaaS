package com.hms.modules.patientbilling;

import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientReceiptTenderResponse;
import com.hms.modules.patientbilling.dto.response.PatientPaymentCollectionReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundReceiptResponse;
import com.hms.modules.patientbilling.service.PatientReceiptPdfService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PatientReceiptPdfServiceTest {

        private final PatientReceiptPdfService service = new PatientReceiptPdfService();

        @Test
        void individualPaymentPdfDoesNotRepresentTheWholeMixedCollection() throws Exception {
                PatientReceiptResponse receipt = paymentReceipt(List.of(
                                new PatientReceiptTenderResponse(UUID.randomUUID(), "RCP-CASH", Instant.now(),
                                                new BigDecimal("200.0000"), "Cash", null, "SUCCESS",
                                                new BigDecimal("300.0000")),
                                new PatientReceiptTenderResponse(UUID.randomUUID(), "RCP-UPI", Instant.now(),
                                                new BigDecimal("100.0000"), "UPI", "UPI-REF-1", "SUCCESS",
                                                new BigDecimal("200.0000"))));

                byte[] bytes = service.payment(receipt);

                assertThat(bytes).startsWith("%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                try (PDDocument document = Loader.loadPDF(bytes)) {
                        assertThat(document.getNumberOfPages()).isEqualTo(1);
                        assertThat(document.getPage(0).getMediaBox().getWidth()).isEqualTo(PDRectangle.A4.getWidth());
                        assertThat(document.getPage(0).getMediaBox().getHeight()).isEqualTo(PDRectangle.A4.getHeight());
                        String content = new PDFTextStripper().getText(document);
                        assertThat(content).contains("RCP-BASE", "Cash", "Amount received", "INR 200.0000",
                                        "Remaining bill balance", "INR 300.0000");
                        assertThat(content).doesNotContain("RCP-UPI", "UPI-REF-1", "Collection total",
                                        "Selected payment");
                }
        }

        @Test
        void consolidatedCollectionPdfHasDistinctIdentityAndAllTenderReceipts() throws Exception {
                UUID collectionId = UUID.randomUUID();
                PatientPaymentCollectionReceiptResponse receipt = new PatientPaymentCollectionReceiptResponse(
                                collectionId, "General Hospital", null, "General Hospital Ltd", "REG-1",
                                "555-0100", "billing@example.test", "Hospital Road", "Main Branch",
                                "555-0101", "Main Street", UUID.randomUUID(), "Patient One", "UHID-1",
                                UUID.randomUUID(), "APT-1", Instant.now(), "Cardiology", "Doctor One",
                                new BigDecimal("500.0000"), "INR", new BigDecimal("300.0000"), Instant.now(),
                                new BigDecimal("200.0000"), "Cashier", List.of(
                                                new PatientReceiptTenderResponse(UUID.randomUUID(), "RCP-CASH",
                                                                Instant.now(),
                                                                new BigDecimal("200.0000"), "Cash", null, "SUCCESS",
                                                                new BigDecimal("300.0000")),
                                                new PatientReceiptTenderResponse(UUID.randomUUID(), "RCP-UPI",
                                                                Instant.now(),
                                                                new BigDecimal("100.0000"), "UPI", "UPI-REF-1",
                                                                "SUCCESS",
                                                                new BigDecimal("200.0000"))),
                                "Asia/Kolkata");

                try (PDDocument document = Loader.loadPDF(service.paymentCollection(receipt))) {
                        String content = new PDFTextStripper().getText(document);
                        assertThat(document.getNumberOfPages()).isEqualTo(1);
                        assertThat(document.getPage(0).getMediaBox().getWidth()).isEqualTo(PDRectangle.A4.getWidth());
                        assertThat(document.getPage(0).getMediaBox().getHeight()).isEqualTo(PDRectangle.A4.getHeight());
                        assertThat(content).contains(
                                        "MIXED PAYMENT COLLECTION RECEIPT", collectionId.toString(),
                                        "RCP-CASH", "RCP-UPI", "UPI-REF-1", "Collection total", "INR 300.0000",
                                        "Remaining bill balance", "INR 200.0000");
                        assertThat(content).doesNotContain("Selected payment");
                }
        }

        @Test
        void refundPdfContainsOriginalReceiptAndProcessedRefundDetails() throws Exception {
                PatientRefundReceiptResponse receipt = new PatientRefundReceiptResponse(
                                UUID.randomUUID(), "General Hospital", "General Hospital Ltd", "REG-1",
                                "555-0100", "billing@example.test", "Hospital Road", "Main Branch",
                                "555-0101", "Main Street", "RFR-1", "RCP-1", "Patient One", "UHID-1",
                                "APT-1", Instant.parse("2026-12-01T10:00:00Z"), Instant.parse("2026-12-02T10:00:00Z"),
                                "UPI", "UPI-REF", new BigDecimal("25.0000"), "INR", "Overpayment",
                                "PROCESSED", "Approver", "Cashier", null, new BigDecimal("500.0000"),
                                "Cardiology", "Doctor One", "Asia/Kolkata");

                byte[] bytes = service.refund(receipt);

                try (PDDocument document = Loader.loadPDF(bytes)) {
                        String content = new PDFTextStripper().getText(document);
                        assertThat(document.getPage(0).getMediaBox().getHeight()).isEqualTo(PDRectangle.A4.getHeight());
                        assertThat(content).contains("RFR-1", "RCP-1", "UHID-1", "APT-1", "UPI-REF",
                                        "INR 25.0000", "Overpayment", "PROCESSED", "Approver", "Cashier",
                                        "Cardiology", "Doctor One");
                }
        }

        @Test
        void longPaymentDetailsPaginateWithoutLosingTenderEntries() throws Exception {
                List<PatientReceiptTenderResponse> tenders = java.util.stream.IntStream.range(0, 80)
                                .mapToObj(index -> new PatientReceiptTenderResponse(UUID.randomUUID(), "RCP-" + index,
                                                Instant.now(), BigDecimal.ONE, "Bank Transfer",
                                                "REFERENCE-" + index + "-LONG-REFERENCE-VALUE", "SUCCESS",
                                                BigDecimal.ZERO))
                                .toList();

                try (PDDocument document = Loader.loadPDF(service.paymentCollection(collectionReceipt(tenders)))) {
                        assertThat(document.getNumberOfPages()).isGreaterThan(1);
                        String content = new PDFTextStripper().getText(document);
                        assertThat(content).contains("RCP-0", "RCP-79", "REFERENCE-79-LONG-REFERENCE-VALUE");
                }
        }

        @Test
        void preservesSupportedUnicodeAndMarksUnsupportedCharactersWithoutChangingAmounts() throws Exception {
                PatientReceiptTenderResponse tender = new PatientReceiptTenderResponse(
                                UUID.randomUUID(), "RCP-UTF", Instant.now(), new BigDecimal("123.4500"),
                                "UPI", null, "SUCCESS", new BigDecimal("376.5500"));
                PatientReceiptResponse receipt = paymentReceipt(List.of(tender), "Hôpital", "José 患者");

                try (PDDocument document = Loader.loadPDF(service.payment(receipt))) {
                        String content = new PDFTextStripper().getText(document);
                        assertThat(content).contains(
                                        "Hôpital", "José [?][?]", "INR 123.4500", "INR 376.5500");
                }
        }

        private static PatientReceiptResponse paymentReceipt(List<PatientReceiptTenderResponse> tenders) {
                return paymentReceipt(tenders, "General Hospital", "Patient One");
        }

        private static PatientReceiptResponse paymentReceipt(
                        List<PatientReceiptTenderResponse> tenders, String hospitalName, String patientName) {
                BigDecimal collectionTotal = tenders.stream()
                                .filter(java.util.Objects::nonNull)
                                .map(tender -> tender.amount())
                                .filter(java.util.Objects::nonNull)
                                .reduce(BigDecimal.ZERO,
                                                (left, right) -> left.add(right == null ? BigDecimal.ZERO : right));
                BigDecimal remainingBalance = tenders.isEmpty()
                                ? null
                                : tenders.getFirst().remainingBalance();
                return new PatientReceiptResponse(
                                UUID.randomUUID(), UUID.randomUUID(), "RCP-BASE", null, Instant.now(), Instant.now(),
                                hospitalName, null, "General Hospital Ltd", "REG-1", "555-0100",
                                "billing@example.test", "Hospital Road", "Main Branch", "555-0101", "Main Street",
                                UUID.randomUUID(), patientName, "UHID-1", UUID.randomUUID(), "APT-1",
                                Instant.now(), "Cardiology", "Doctor One", new BigDecimal("500.0000"), "INR",
                                tenders.isEmpty() ? BigDecimal.ZERO : tenders.getFirst().amount(),
                                "Cash", null, "Cashier", remainingBalance,
                                UUID.randomUUID(), collectionTotal, tenders, "Asia/Kolkata",
                                null, null);
        }

        private static PatientPaymentCollectionReceiptResponse collectionReceipt(
                        List<PatientReceiptTenderResponse> tenders) {
                BigDecimal total = tenders.stream()
                                .filter(java.util.Objects::nonNull)
                                .map(tender -> tender.amount())
                                .filter(java.util.Objects::nonNull)
                                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
                return new PatientPaymentCollectionReceiptResponse(
                                UUID.randomUUID(), "General Hospital", null, "General Hospital Ltd", "REG-1",
                                "555-0100", "billing@example.test", "Hospital Road", "Main Branch",
                                "555-0101", "Main Street", UUID.randomUUID(), "Patient One", "UHID-1",
                                UUID.randomUUID(), "APT-1", Instant.now(), "Cardiology", "Doctor One",
                                new BigDecimal("500.0000"), "INR", total, Instant.now(), BigDecimal.ZERO,
                                "Cashier", tenders, "Asia/Kolkata");
        }
}
