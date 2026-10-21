package com.hms.modules.report.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Reporting and export configuration (§42, §56, §58). Export files are written by the shared
 * object-storage provider; database rows hold only metadata and the server-generated storage key.
 */
@Component
@ConfigurationProperties(prefix = "hms.report")
public class ReportProperties {

    /** Maximum number of PENDING exports drained per worker iteration. */
    private int exportBatchSize = 5;

    /** Hard upper bound on rows materialized into a single export (guards oversized exports). */
    private int exportMaxRows = 100_000;

    /** Page size used when streaming rows while rendering an export. */
    private int exportPageSize = 1_000;

    /** Lifetime in seconds of a generated export download access token. */
    private long accessTokenTtlSeconds = 300;

    /** HMAC secret used to sign export access tokens. When blank a random per-boot secret is used. */
    private String accessSecret = "";

    public int getExportBatchSize() { return exportBatchSize; }
    public void setExportBatchSize(int exportBatchSize) { this.exportBatchSize = exportBatchSize; }

    public int getExportMaxRows() { return exportMaxRows; }
    public void setExportMaxRows(int exportMaxRows) { this.exportMaxRows = exportMaxRows; }

    public int getExportPageSize() { return exportPageSize; }
    public void setExportPageSize(int exportPageSize) { this.exportPageSize = exportPageSize; }

    public long getAccessTokenTtlSeconds() { return accessTokenTtlSeconds; }
    public void setAccessTokenTtlSeconds(long accessTokenTtlSeconds) { this.accessTokenTtlSeconds = accessTokenTtlSeconds; }

    public String getAccessSecret() { return accessSecret; }
    public void setAccessSecret(String accessSecret) { this.accessSecret = accessSecret; }
}
