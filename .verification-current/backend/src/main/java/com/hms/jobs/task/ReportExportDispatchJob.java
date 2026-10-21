package com.hms.jobs.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.hms.modules.report.service.ReportExportService;
/**
 * Durable worker that drains due report exports (§42, §56). Each export is rendered by
 * {@link ReportExportService#processPending} under the tenant context persisted on the job row.
 */
@Component
@ConditionalOnProperty(prefix = "hms.jobs.report-export", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class ReportExportDispatchJob {

    private static final Logger log = LoggerFactory.getLogger(ReportExportDispatchJob.class);

    private final ReportExportService exportService;
    private final int batchSize;

    public ReportExportDispatchJob(ReportExportService exportService,
                                   @Value("${hms.jobs.report-export.batch-size:5}") int batchSize) {
        this.exportService = exportService;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${hms.jobs.report-export.fixed-delay-ms:30000}",
            initialDelayString = "${hms.jobs.report-export.initial-delay-ms:30000}")
    public void drainDueExports() {
        try {
            int processed = exportService.processPending(batchSize);
            if (processed > 0) {
                log.debug("Report export worker processed {} export(s)", processed);
            }
        } catch (RuntimeException exception) {
            log.warn("Report export worker iteration failed", exception);
        }
    }
}