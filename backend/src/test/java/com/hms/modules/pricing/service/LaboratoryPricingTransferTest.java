package com.hms.modules.pricing.service;

import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LaboratoryPricingTransferTest {
    AuthorizationService auth=mock(AuthorizationService.class);
    LaboratoryPricing pricing=mock(LaboratoryPricing.class);
    LaboratoryPricingTransfer transfer=new LaboratoryPricingTransfer(pricing,auth);
    @Test void handlesQuotedCellsAndRejectsMalformedCsv() {
        assertThat(LaboratoryPricingTransfer.parse("a,\"b,c\"\n").getFirst()).containsExactly("a","b,c");
        assertThatThrownBy(()->LaboratoryPricingTransfer.parse("\"unterminated")).hasMessageContaining("Unterminated");
        assertThat(LaboratoryPricingTransfer.cell("  =SUM(A1)")).startsWith("\"'");
    }
    @Test void malformedRowsNeverPublishOrPersistAPreview() throws Exception {
        var file=new MockMultipartFile("file","prices.csv","text/csv",
            (transfer.template()+"invalid,,,,,,,\n").getBytes(StandardCharsets.UTF_8));
        var result=transfer.validate(file);
        assertThat(result.valid()).isFalse();
        assertThat(result.rows().getFirst().errors().getFirst()).contains("File row 2");
        verifyNoInteractions(pricing);
    }
    @Test void workbookRoundTripsEightTemplateColumns() {
        byte[] bytes=transfer.workbook(transfer.template());
        assertThat(LaboratoryWorkbookReader.read(bytes).getFirst()).hasSize(8).contains("Test ID");
    }
    @Test void rejectsOversizeAndInvalidHeaders() {
        var file=new MockMultipartFile("file","prices.csv","text/csv",new byte[2_000_001]);
        assertThatThrownBy(()->transfer.validate(file)).hasMessageContaining("2 MB");
        assertThatThrownBy(()->transfer.validate(new MockMultipartFile("file","prices.csv","text/csv","bad".getBytes())))
            .hasMessageContaining("headers");
    }
}
