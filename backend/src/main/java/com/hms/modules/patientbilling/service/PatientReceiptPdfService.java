package com.hms.modules.patientbilling.service;

import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientReceiptTenderResponse;
import com.hms.modules.patientbilling.dto.response.PatientPaymentCollectionReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundReceiptResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class PatientReceiptPdfService {

    private static final float MARGIN = 42f;
    private static final float BOTTOM = 42f;
    private static final float BODY_SIZE = 10f;
    private static final float LINE_HEIGHT = 15f;
    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final Pattern DATA_IMAGE = Pattern.compile(
            "^data:image/(png|jpeg);base64,([A-Za-z0-9+/=]+)$", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);

    public byte[] payment(PatientReceiptResponse receipt) {
        List<String[]> rows = new ArrayList<>();
        add(rows, "Receipt number", receipt.receiptNumber());
        add(rows, "Payment date and time", format(receipt.issuedAt(), receipt.timeZone()));
        add(rows, "Patient", receipt.patientName());
        add(rows, "Patient ID", receipt.patientId());
        add(rows, "UHID", receipt.patientUhid());
        add(rows, "Appointment", receipt.appointmentNumber());
        add(rows, "Appointment date", format(receipt.appointmentDateTime(), receipt.timeZone()));
        add(rows, "Department", receipt.departmentName());
        add(rows, "Doctor", receipt.doctorName());
        add(rows, "Consultation fee", money(receipt.consultationFee(), receipt.currencyCode()));
        add(rows, "Payment method", receipt.paymentMethod());
        add(rows, "Transaction reference", receipt.transactionReference());
        add(rows, "Amount received", money(receipt.amountReceived(), receipt.currencyCode()));
        add(rows, "Remaining bill balance", money(receipt.remainingBalance(), receipt.currencyCode()));
        add(rows, "Collected by", receipt.collectedBy());
        add(rows, "Generated", format(receipt.createdAt(), receipt.timeZone()));
        return create("PAYMENT RECEIPT", receipt.hospitalName(), receipt.hospitalLogoUrl(),
                receipt.hospitalLegalName(), receipt.hospitalRegistrationNumber(), receipt.hospitalAddress(),
                receipt.hospitalPhone(), receipt.hospitalEmail(), receipt.branchName(), receipt.branchAddress(),
                receipt.branchPhone(), rows);
    }

    public byte[] paymentCollection(PatientPaymentCollectionReceiptResponse receipt) {
        List<String[]> rows = new ArrayList<>();
        add(rows, "Collection ID", receipt.collectionId());
        add(rows, "Collection date and time", format(receipt.collectionDateTime(), receipt.timeZone()));
        add(rows, "Patient", receipt.patientName());
        add(rows, "Patient ID", receipt.patientId());
        add(rows, "UHID", receipt.patientUhid());
        add(rows, "Appointment", receipt.appointmentNumber());
        add(rows, "Appointment date", format(receipt.appointmentDateTime(), receipt.timeZone()));
        add(rows, "Department", receipt.departmentName());
        add(rows, "Doctor", receipt.doctorName());
        add(rows, "Consultation fee", money(receipt.consultationFee(), receipt.currencyCode()));
        add(rows, "Tender details", "");
        for (PatientReceiptTenderResponse tender : receipt.tenders()) {
            String details = String.join(" | ",
                    text(tender.paymentMethod()),
                    money(tender.amount(), receipt.currencyCode()),
                    text(tender.transactionReference()),
                    "Tender receipt " + text(tender.receiptNumber()));
            add(rows, "Tender", details);
        }
        add(rows, "Collection total", money(receipt.collectionTotal(), receipt.currencyCode()));
        add(rows, "Remaining bill balance", money(receipt.remainingBalance(), receipt.currencyCode()));
        add(rows, "Collected by", receipt.collectedBy());
        add(rows, "Generated", format(receipt.collectionDateTime(), receipt.timeZone()));
        return create("MIXED PAYMENT COLLECTION RECEIPT", receipt.hospitalName(), receipt.hospitalLogoUrl(),
                receipt.hospitalLegalName(), receipt.hospitalRegistrationNumber(), receipt.hospitalAddress(),
                receipt.hospitalPhone(), receipt.hospitalEmail(), receipt.branchName(), receipt.branchAddress(),
                receipt.branchPhone(), rows);
    }

    public byte[] refund(PatientRefundReceiptResponse receipt) {
        List<String[]> rows = new ArrayList<>();
        add(rows, "Refund receipt number", receipt.refundReceiptNumber());
        add(rows, "Original payment receipt", receipt.originalReceiptNumber());
        add(rows, "Refund date and time", format(receipt.refundDateTime(), receipt.timeZone()));
        add(rows, "Patient", receipt.patientName());
        add(rows, "UHID", receipt.patientUhid());
        add(rows, "Appointment", receipt.appointmentNumber());
        add(rows, "Appointment date", format(receipt.appointmentDateTime(), receipt.timeZone()));
        add(rows, "Department", receipt.departmentName());
        add(rows, "Doctor", receipt.doctorName());
        add(rows, "Original payment method", receipt.originalPaymentMethod());
        add(rows, "Original transaction reference", receipt.originalTransactionReference());
        add(rows, "Consultation fee", money(receipt.consultationFee(), receipt.currencyCode()));
        add(rows, "Refund amount", money(receipt.refundAmount(), receipt.currencyCode()));
        add(rows, "Reason", receipt.refundReason());
        add(rows, "Status", receipt.refundStatus());
        add(rows, "Approved by", receipt.approvedBy());
        add(rows, "Execution method", receipt.executionMethod());
        add(rows, "Executed amount", money(receipt.executedAmount(), receipt.currencyCode()));
        add(rows, "Execution reference", receipt.executionReference());
        add(rows, "Execution notes", receipt.executionNotes());
        add(rows, "Processed by", receipt.processedBy());
        add(rows, "Generated", format(receipt.refundDateTime(), receipt.timeZone()));
        return create("CONSULTATION REFUND RECEIPT", receipt.hospitalName(), receipt.hospitalLogoUrl(),
                receipt.hospitalLegalName(), receipt.hospitalRegistrationNumber(), receipt.hospitalAddress(),
                receipt.hospitalPhone(), receipt.hospitalEmail(), receipt.branchName(), receipt.branchAddress(),
                receipt.branchPhone(), rows);
    }

    private byte[] create(
            String title,
            String hospitalName,
            String logoUrl,
            String legalName,
            String registrationNumber,
            String hospitalAddress,
            String hospitalPhone,
            String hospitalEmail,
            String branchName,
            String branchAddress,
            String branchPhone,
            List<String[]> rows) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = new Page(document, title, hospitalName, logoUrl, legalName, registrationNumber,
                    hospitalAddress, hospitalPhone, hospitalEmail, branchName, branchAddress, branchPhone);
            for (String[] row : rows) {
                if (row[0].equals("Tender details")) {
                    page.section("PAYMENT BREAKDOWN");
                } else {
                    page.entry(row[0], row[1]);
                }
            }
            page.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Receipt PDF could not be generated", exception);
        }
    }

    private static void add(List<String[]> rows, String label, Object value) {
        rows.add(new String[] {label, text(value)});
    }

    private static String text(Object value) {
        return value == null || value.toString().isBlank() ? "—" : value.toString();
    }

    private static String money(BigDecimal amount, String currencyCode) {
        return amount == null ? "—" : text(currencyCode) + " " + amount.toPlainString();
    }

    private static String format(Instant value, String timeZone) {
        if (value == null) {
            return "—";
        }
        ZoneId zone = timeZone == null || timeZone.isBlank() ? ZoneId.of("UTC") : ZoneId.of(timeZone);
        return DATE_TIME.withZone(zone).format(value) + " (" + zone + ")";
    }

    private static String safePdfText(String value) throws IOException {
        String normalized = value.replace("₹", "INR ")
                .replace('—', '-')
                .replace('–', '-')
                .replace('·', '-')
                .replace('’', '\'');
        StringBuilder safe = new StringBuilder(normalized.length());
        for (int offset = 0; offset < normalized.length();) {
            int codePoint = normalized.codePointAt(offset);
            String character = new String(Character.toChars(codePoint));
            if (Character.isISOControl(codePoint)) {
                safe.append("[?]");
            } else {
                try {
                    REGULAR.encode(character);
                    safe.append(character);
                } catch (IllegalArgumentException unsupportedCharacter) {
                    safe.append("[?]");
                }
            }
            offset += Character.charCount(codePoint);
        }
        return safe.toString();
    }

    private static PDImageXObject dataImage(PDDocument document, String logoUrl) throws IOException {
        if (logoUrl == null) {
            return null;
        }
        var matcher = DATA_IMAGE.matcher(logoUrl);
        if (!matcher.matches()) {
            return null;
        }
        byte[] imageBytes = Base64.getDecoder().decode(matcher.group(2));
        return PDImageXObject.createFromByteArray(document, imageBytes, "hospital-logo");
    }

    private static final class Page {
        private final PDDocument document;
        private final String title;
        private final String hospitalName;
        private final String logoUrl;
        private final String legalName;
        private final String registrationNumber;
        private final String hospitalAddress;
        private final String hospitalPhone;
        private final String hospitalEmail;
        private final String branchName;
        private final String branchAddress;
        private final String branchPhone;
        private PDPageContentStream stream;
        private float y;

        private Page(
                PDDocument document,
                String title,
                String hospitalName,
                String logoUrl,
                String legalName,
                String registrationNumber,
                String hospitalAddress,
                String hospitalPhone,
                String hospitalEmail,
                String branchName,
                String branchAddress,
                String branchPhone) throws IOException {
            this.document = document;
            this.title = title;
            this.hospitalName = hospitalName;
            this.logoUrl = logoUrl;
            this.legalName = legalName;
            this.registrationNumber = registrationNumber;
            this.hospitalAddress = hospitalAddress;
            this.hospitalPhone = hospitalPhone;
            this.hospitalEmail = hospitalEmail;
            this.branchName = branchName;
            this.branchAddress = branchAddress;
            this.branchPhone = branchPhone;
            newPage();
        }

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - MARGIN;
            PDImageXObject logo = dataImage(document, logoUrl);
            float nameX = MARGIN;
            if (logo != null) {
                stream.drawImage(logo, MARGIN, y - 42f, 42f, 42f);
                nameX += 52f;
            }
            draw(hospitalName, nameX, y - 14f, BOLD, 16f);
            y -= 28f;
            if (legalName != null && !legalName.isBlank()) {
                draw(legalName, nameX, y, REGULAR, 9f);
                y -= LINE_HEIGHT;
            }
            if (registrationNumber != null && !registrationNumber.isBlank()) {
                draw("Registration: " + registrationNumber, nameX, y, REGULAR, 9f);
                y -= LINE_HEIGHT;
            }
            y = wrapped("Address", hospitalAddress, y, 9f);
            y = wrapped("Contact", String.join(" | ",
                    blankDash(branchPhone == null ? hospitalPhone : branchPhone),
                    blankDash(hospitalEmail)), y, 9f);
            if (branchName != null && !branchName.isBlank()) {
                y = wrapped("Branch", String.join(" | ", branchName, blankDash(branchAddress)), y, 9f);
            }
            y -= 4f;
            line(MARGIN, y, PDRectangle.A4.getWidth() - MARGIN, y);
            y -= 30f;
            draw(title, MARGIN, y, BOLD, 14f);
            y -= 28f;
        }

        private void section(String value) throws IOException {
            ensureSpace(28f);
            y -= 2f;
            draw(value, MARGIN, y, BOLD, 10f);
            y -= 17f;
        }

        private void entry(String label, String value) throws IOException {
            String[] lines = wrap(safePdfText(value), REGULAR, BODY_SIZE,
                    PDRectangle.A4.getWidth() - 2 * MARGIN - 150f);
            String safeLabel = safePdfText(label);
            boolean inline = BOLD.getStringWidth(safeLabel) / 1000f * BODY_SIZE <= 138f;
            ensureSpace((inline ? 1f : 2f) * LINE_HEIGHT + 4f);
            if (!inline) {
                draw(safeLabel, MARGIN, y, BOLD, BODY_SIZE);
                y -= LINE_HEIGHT;
            }
            for (int index = 0; index < lines.length; index++) {
                if (y - LINE_HEIGHT < BOTTOM) {
                    newPage();
                    if (index > 0 || !inline) {
                        draw(safeLabel + " (continued)", MARGIN, y, BOLD, BODY_SIZE);
                        y -= LINE_HEIGHT;
                    }
                }
                if (index == 0 && inline) {
                    draw(safeLabel, MARGIN, y, BOLD, BODY_SIZE);
                    draw("  " + lines[index], MARGIN + 150f, y, REGULAR, BODY_SIZE);
                } else {
                    draw(lines[index], MARGIN + (inline ? 150f : 8f), y, REGULAR, BODY_SIZE);
                }
                y -= LINE_HEIGHT;
            }
            y -= 4f;
        }

        private float wrapped(String label, String value, float startY, float size) throws IOException {
            String content = safePdfText(blankDash(value));
            String[] lines = wrap(content, REGULAR, size,
                    PDRectangle.A4.getWidth() - 2 * MARGIN - 64f);
            float currentY = startY;
            for (int index = 0; index < lines.length; index++) {
                draw(index == 0 ? safePdfText(label + ": ") + lines[index] : lines[index],
                        MARGIN, currentY, REGULAR, size);
                currentY -= 12f;
            }
            return currentY;
        }

        private void ensureSpace(float height) throws IOException {
            if (y - height < BOTTOM) {
                newPage();
            }
        }

        private void draw(String value, float x, float yPosition, PDFont font, float size) throws IOException {
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(x, yPosition);
            stream.showText(safePdfText(value));
            stream.endText();
        }

        private void line(float x1, float y1, float x2, float y2) throws IOException {
            stream.moveTo(x1, y1);
            stream.lineTo(x2, y2);
            stream.stroke();
        }

        private void close() throws IOException {
            stream.close();
        }

        private static String blankDash(String value) {
            return value == null || value.isBlank() ? "—" : value;
        }

        private static String[] wrap(String value, PDFont font, float size, float width) throws IOException {
            String[] words = value.split("\\s+");
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : words) {
                String remaining = word;
                while (!remaining.isEmpty()) {
                    String separator = line.isEmpty() ? "" : " ";
                    String candidate = line + separator + remaining;
                    if (font.getStringWidth(candidate) / 1000f * size <= width) {
                        line.append(separator).append(remaining);
                        remaining = "";
                    } else if (!line.isEmpty()) {
                        lines.add(line.toString());
                        line.setLength(0);
                    } else {
                        int split = remaining.length();
                        while (split > 1
                                && font.getStringWidth(remaining.substring(0, split)) / 1000f * size > width) {
                            split--;
                        }
                        lines.add(remaining.substring(0, split));
                        remaining = remaining.substring(split);
                    }
                }
            }
            if (!line.isEmpty()) {
                lines.add(line.toString());
            }
            return lines.isEmpty() ? new String[] {"—"} : lines.toArray(String[]::new);
        }
    }
}
