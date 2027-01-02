package com.hms.modules.laboratory.service;

import com.hms.common.exception.ConflictException;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabResult;
import com.hms.modules.laboratory.entity.LabResultValue;
import com.hms.modules.laboratory.repository.LabResultRepository;
import com.hms.modules.laboratory.repository.LabResultValueRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

@Service
public class LabReportPdfService {

    private static final String FINALIZED_STATUS = "FINALIZED";
    private static final float MARGIN = 48f;
    private static final float LINE_HEIGHT = 15f;
    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    private final LabResultRepository resultRepository;
    private final LabResultValueRepository valueRepository;

    public LabReportPdfService(
            LabResultRepository resultRepository,
            LabResultValueRepository valueRepository) {
        this.resultRepository = resultRepository;
        this.valueRepository = valueRepository;
    }

    public byte[] generate(LabOrder order, String reportNumber, List<LabOrderItem> items) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = new Page(document);
            page.line("LABORATORY REPORT", true, 16f);
            page.line("Report: " + reportNumber, true, 11f);
            page.line("Order: " + text(order.getOrderNumber()), false, 10f);
            page.line("Referred by: " + text(order.getOrderedByDoctorName()), false, 10f);
            page.line("Patient ID: " + text(order.getPatientId()), false, 10f);
            page.line("Registered: " + text(order.getOrderedAt()), false, 10f);
            page.line("", false, 10f);

            for (LabOrderItem item : items) {
                if (!"COMPLETED".equals(item.getStatus())) {
                    continue;
                }
                LabResult result = resultRepository
                        .findFirstByLabOrderItemIdOrderByCreatedAtDesc(item.getId())
                        .filter(value -> FINALIZED_STATUS.equals(value.getStatus()))
                        .orElseThrow(() -> new ConflictException(
                                "LAB_REPORT_INCOMPLETE", "A test result is not finalized"));
                page.line(text(item.getTestNameSnapshot()) + " (" + text(item.getTestCodeSnapshot()) + ")",
                        true, 11f);
                page.line("Result: " + text(result.getResultSummary()), false, 10f);
                for (LabResultValue value : valueRepository.findByLabResultId(result.getId())) {
                    page.line("  " + text(value.getParameterName()) + ": " + resultValue(value), false, 10f);
                }
                page.line("", false, 10f);
            }

            page.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Lab report PDF could not be generated", exception);
        }
    }

    private static String resultValue(LabResultValue value) {
        String result = value.getValueText();
        if (result == null && value.getNumericValue() != null) {
            BigDecimal numeric = value.getNumericValue().stripTrailingZeros();
            result = numeric.toPlainString();
        }
        StringBuilder text = new StringBuilder(text(result));
        if (value.getUnit() != null && !value.getUnit().isBlank()) {
            text.append(' ').append(value.getUnit());
        }
        if (value.getReferenceRange() != null && !value.getReferenceRange().isBlank()) {
            text.append(" (reference: ").append(value.getReferenceRange()).append(')');
        }
        if (value.getAbnormalFlag() != null && !value.getAbnormalFlag().isBlank()) {
            text.append(" [").append(value.getAbnormalFlag()).append(']');
        }
        return text.toString();
    }

    private static String text(Object value) {
        return value == null || value.toString().isBlank() ? "-" : value.toString();
    }

    private static String safePdfText(String value) throws IOException {
        StringBuilder safe = new StringBuilder(value.length());
        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            String character = new String(Character.toChars(codePoint));
            if (Character.isISOControl(codePoint)) {
                safe.append(' ');
            } else {
                try {
                    REGULAR.encode(character);
                    safe.append(character);
                } catch (IllegalArgumentException unsupportedCharacter) {
                    safe.append('?');
                }
            }
            offset += Character.charCount(codePoint);
        }
        return safe.toString();
    }

    private static final class Page implements AutoCloseable {
        private final PDDocument document;
        private PDPageContentStream stream;
        private float y;

        private Page(PDDocument document) throws IOException {
            this.document = document;
            newPage();
        }

        private void line(String value, boolean bold, float fontSize) throws IOException {
            String safe = safePdfText(Objects.toString(value, ""));
            for (int start = 0; start < safe.length(); start += 105) {
                if (y < MARGIN) {
                    newPage();
                }
                String part = safe.substring(start, Math.min(start + 105, safe.length()));
                stream.beginText();
                stream.setFont(bold ? BOLD : REGULAR, fontSize);
                stream.newLineAtOffset(MARGIN, y);
                stream.showText(part);
                stream.endText();
                y -= LINE_HEIGHT;
            }
        }

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - MARGIN;
        }

        @Override
        public void close() throws IOException {
            if (stream != null) {
                stream.close();
            }
        }
    }
}
