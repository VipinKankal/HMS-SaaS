package com.hms.modules.dicom.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.dicom.config.PacsProperties;
import com.hms.modules.dicom.dto.response.PacsHealth;
import com.hms.modules.dicom.dto.response.PacsInstanceMetadata;
import com.hms.modules.dicom.dto.response.PacsSeriesMetadata;
import com.hms.modules.dicom.dto.response.PacsStudyMetadata;
import com.hms.modules.dicom.dto.response.PacsStudyReference;
import com.hms.modules.dicom.entity.PacsStudyRegistration;
import com.hms.modules.dicom.PacsClient;
/**
 * HTTP adapter for the configured PACS bridge. Every path is configurable, so the same adapter
 * targets a documented JSON contract, Orthanc or dcm4chee.
 */
public class HttpPacsClient implements PacsClient {

    private static final String NOT_CONFIGURED_CODE = "PACS_NOT_CONFIGURED";
    private static final String UNAVAILABLE_CODE = "PACS_UNAVAILABLE";
    private static final String REJECTED_CODE = "PACS_REQUEST_REJECTED";
    private static final String STUDY_NOT_FOUND_CODE = "PACS_STUDY_NOT_FOUND";

    private final RestClient restClient;
    private final PacsProperties properties;

    public HttpPacsClient(RestClient restClient, PacsProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Override
    public PacsStudyReference createStudyReference(PacsStudyRegistration registration) {
        requireConfigured();
        try {
            PacsStudyReference reference = restClient.post()
                    .uri(properties.getCreateStudyPath())
                    .body(registration)
                    .retrieve()
                    .body(PacsStudyReference.class);
            String studyUid = reference == null || reference.studyInstanceUid() == null
                    ? registration.studyInstanceUid()
                    : reference.studyInstanceUid();
            String pacsSystem = reference == null || reference.pacsSystem() == null
                    ? properties.getProvider()
                    : reference.pacsSystem();
            String pacsStudyId = reference == null ? null : reference.pacsStudyId();
            return new PacsStudyReference(studyUid, pacsStudyId, pacsSystem);
        } catch (RestClientException exception) {
            throw translate(exception, "PACS rejected the study reference request");
        }
    }

    @Override
    public PacsStudyMetadata getStudy(String studyInstanceUid) {
        requireConfigured();
        try {
            return restClient.get()
                    .uri(properties.getStudyPathTemplate(), studyInstanceUid)
                    .retrieve()
                    .body(PacsStudyMetadata.class);
        } catch (RestClientException exception) {
            throw translate(exception, "PACS study could not be retrieved");
        }
    }

    @Override
    public List<PacsSeriesMetadata> getSeries(String studyInstanceUid) {
        requireConfigured();
        try {
            PacsSeriesMetadata[] series = restClient.get()
                    .uri(properties.getSeriesPathTemplate(), studyInstanceUid)
                    .retrieve()
                    .body(PacsSeriesMetadata[].class);
            return series == null ? List.of() : List.of(series);
        } catch (RestClientException exception) {
            throw translate(exception, "PACS series could not be retrieved");
        }
    }

    @Override
    public PacsInstanceMetadata getInstance(String seriesInstanceUid, String sopInstanceUid) {
        requireConfigured();
        try {
            return restClient.get()
                    .uri(properties.getInstancePathTemplate(), seriesInstanceUid, sopInstanceUid)
                    .retrieve()
                    .body(PacsInstanceMetadata.class);
        } catch (RestClientException exception) {
            throw translate(exception, "PACS instance could not be retrieved");
        }
    }

    @Override
    public String getViewerUrl(String studyInstanceUid) {
        requireConfigured();
        String template = properties.getViewerUrlTemplate();
        if (template != null && !template.isBlank()) {
            return template.replace("{studyInstanceUid}", studyInstanceUid);
        }
        try {
            PacsViewerPayload payload = restClient.get()
                    .uri(properties.getViewerPathTemplate(), studyInstanceUid)
                    .retrieve()
                    .body(PacsViewerPayload.class);
            if (payload == null) {
                throw new ExternalServiceException(UNAVAILABLE_CODE, "PACS returned an empty viewer response");
            }
            return payload.resolvedUrl();
        } catch (RestClientException exception) {
            throw translate(exception, "PACS viewer URL could not be retrieved");
        }
    }

    @Override
    public PacsHealth healthCheck() {
        if (!properties.isConfigured()) {
            return PacsHealth.down("PACS client is not configured");
        }
        try {
            restClient.get()
                    .uri(properties.getHealthPath())
                    .retrieve()
                    .toBodilessEntity();
            return PacsHealth.up("PACS bridge reachable");
        } catch (Exception exception) {
            return PacsHealth.down("PACS bridge unreachable: " + exception.getClass().getSimpleName());
        }
    }

    private void requireConfigured() {
        if (!properties.isConfigured()) {
            throw new ExternalServiceException(NOT_CONFIGURED_CODE, "PACS integration is not configured");
        }
    }

    private RuntimeException translate(RestClientException exception, String message) {
        if (exception instanceof RestClientResponseException response) {
            if (response.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return new ResourceNotFoundException(STUDY_NOT_FOUND_CODE, message);
            }
            if (response.getStatusCode().is4xxClientError()) {
                return new ExternalServiceException(REJECTED_CODE, message, exception);
            }
        }
        return new ExternalServiceException(UNAVAILABLE_CODE, message, exception);
    }

    /**
     * Accepted viewer response shapes: {@code {"viewerUrl": "..."}} or {@code {"url": "..."}}.
     */
    public record PacsViewerPayload(String viewerUrl, String url) {
        String resolvedUrl() {
            return viewerUrl != null ? viewerUrl : url;
        }
    }
}
