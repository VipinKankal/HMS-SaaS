package com.hms.modules.laboratory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabResult;
import com.hms.modules.laboratory.entity.LabResultValue;
import com.hms.modules.laboratory.repository.LabResultRepository;
import com.hms.modules.laboratory.repository.LabResultValueRepository;
import com.hms.modules.laboratory.service.LabReportPdfService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LabReportPdfServiceTest {

    @Mock
    private LabResultRepository resultRepository;

    @Mock
    private LabResultValueRepository valueRepository;

    @Test
    void generatedPdfContainsFinalizedClinicalResultsWithoutBillingData() throws Exception {
        LabReportPdfService service = new LabReportPdfService(resultRepository, valueRepository);
        LabOrder order = new LabOrder();
        order.setOrderNumber("LAB-000001");
        order.setPatientId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        LabOrderItem item = new LabOrderItem();
        item.setId(UUID.randomUUID());
        item.setStatus("COMPLETED");
        item.setTestNameSnapshot("Complete Blood Count");
        item.setTestCodeSnapshot("CBC");
        item.setPriceSnapshot(new java.math.BigDecimal("600"));
        LabResult result = new LabResult();
        result.setId(UUID.randomUUID());
        result.setStatus("FINALIZED");
        result.setResultSummary("Within normal limits");
        LabResultValue value = new LabResultValue();
        value.setParameterName("Hemoglobin");
        value.setNumericValue(new java.math.BigDecimal("13.2"));
        value.setUnit("g/dL");
        when(resultRepository.findFirstByLabOrderItemIdOrderByCreatedAtDesc(item.getId()))
                .thenReturn(Optional.of(result));
        when(valueRepository.findByLabResultId(result.getId())).thenReturn(List.of(value));

        byte[] pdf = service.generate(order, "RPT-000001", List.of(item));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            String content = new PDFTextStripper().getText(document);
            assertThat(content).contains(
                    "LABORATORY REPORT", "RPT-000001", "Complete Blood Count", "Within normal limits",
                    "Hemoglobin: 13.2 g/dL");
            assertThat(content).doesNotContain("600", "price", "billing");
        }
    }
}
