package com.hms.modules.dicom.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration for the PACS/DICOM adapter (§33, §59).
 *
 * <p>The default endpoints follow a documented JSON bridge contract. A deployment targeting
 * Orthanc or dcm4chee can override every path template without a code change. When
 * {@code hms.pacs.enabled} is false or {@code base-url} is blank the client fails closed and
 * reports itself DOWN rather than fabricating success.</p>
 */
@Component
@ConfigurationProperties(prefix = "hms.pacs")
public class PacsProperties {

    /** Master switch; when false every PACS call fails closed. */
    private boolean enabled = true;

    /** Logical PACS product name persisted with the study (e.g. orthanc, dcm4chee, generic). */
    private String provider = "generic";

    /** Base URL of the PACS bridge, e.g. {@code https://pacs.internal.example}. */
    private String baseUrl = "";

    /** Optional HTTP Basic username. */
    private String username = "";

    /** Optional HTTP Basic password. Never logged. */
    private String password = "";

    /** Optional bearer token; takes precedence over basic authentication. Never logged. */
    private String authToken = "";

    /** Optional external viewer template; {@code {studyInstanceUid}} is substituted. */
    private String viewerUrlTemplate = "";

    /** DICOM UID root prefix. The default {@code 2.25} arc derives from a random UUID. */
    private String uidRoot = "2.25";

    private int connectTimeoutMs = 3000;

    private int readTimeoutMs = 10000;

    private String createStudyPath = "/studies";

    private String studyPathTemplate = "/studies/{studyInstanceUid}";

    private String seriesPathTemplate = "/studies/{studyInstanceUid}/series";

    private String instancePathTemplate = "/series/{seriesInstanceUid}/instances/{sopInstanceUid}";

    private String viewerPathTemplate = "/studies/{studyInstanceUid}/viewer";

    private String healthPath = "/health";

    public boolean isConfigured() {
        return enabled && baseUrl != null && !baseUrl.isBlank();
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getAuthToken() { return authToken; }
    public void setAuthToken(String authToken) { this.authToken = authToken; }

    public String getViewerUrlTemplate() { return viewerUrlTemplate; }
    public void setViewerUrlTemplate(String viewerUrlTemplate) { this.viewerUrlTemplate = viewerUrlTemplate; }

    public String getUidRoot() { return uidRoot; }
    public void setUidRoot(String uidRoot) { this.uidRoot = uidRoot; }

    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(int connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }

    public int getReadTimeoutMs() { return readTimeoutMs; }
    public void setReadTimeoutMs(int readTimeoutMs) { this.readTimeoutMs = readTimeoutMs; }

    public String getCreateStudyPath() { return createStudyPath; }
    public void setCreateStudyPath(String createStudyPath) { this.createStudyPath = createStudyPath; }

    public String getStudyPathTemplate() { return studyPathTemplate; }
    public void setStudyPathTemplate(String studyPathTemplate) { this.studyPathTemplate = studyPathTemplate; }

    public String getSeriesPathTemplate() { return seriesPathTemplate; }
    public void setSeriesPathTemplate(String seriesPathTemplate) { this.seriesPathTemplate = seriesPathTemplate; }

    public String getInstancePathTemplate() { return instancePathTemplate; }
    public void setInstancePathTemplate(String instancePathTemplate) { this.instancePathTemplate = instancePathTemplate; }

    public String getViewerPathTemplate() { return viewerPathTemplate; }
    public void setViewerPathTemplate(String viewerPathTemplate) { this.viewerPathTemplate = viewerPathTemplate; }

    public String getHealthPath() { return healthPath; }
    public void setHealthPath(String healthPath) { this.healthPath = healthPath; }
}
