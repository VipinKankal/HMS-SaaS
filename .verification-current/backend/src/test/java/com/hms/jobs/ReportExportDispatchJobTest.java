package com.hms.jobs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.jobs.task.ReportExportDispatchJob;
import com.hms.modules.report.service.ReportExportService;
@ExtendWith(MockitoExtension.class)
class ReportExportDispatchJobTest {

    @Mock private ReportExportService exportService;

    @Test
    void drainsPendingExportsWithConfiguredBatchSize() {
        when(exportService.processPending(5)).thenReturn(2);

        new ReportExportDispatchJob(exportService, 5).drainDueExports();

        verify(exportService).processPending(eq(5));
    }

    @Test
    void swallowsWorkerFailureSoSchedulingContinues() {
        doThrow(new IllegalStateException("db unavailable")).when(exportService).processPending(5);

        assertThatCode(() -> new ReportExportDispatchJob(exportService, 5).drainDueExports())
                .doesNotThrowAnyException();
    }
}