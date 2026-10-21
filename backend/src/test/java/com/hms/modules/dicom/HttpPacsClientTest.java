package com.hms.modules.dicom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.dicom.config.PacsClientConfiguration;
import com.hms.modules.dicom.config.PacsProperties;
import com.hms.modules.dicom.dto.response.PacsHealth;
import com.hms.modules.dicom.dto.response.PacsInstanceMetadata;
import com.hms.modules.dicom.dto.response.PacsSeriesMetadata;
import com.hms.modules.dicom.dto.response.PacsStudyMetadata;
import com.hms.modules.dicom.dto.response.PacsStudyReference;
import com.hms.modules.dicom.entity.PacsStudyRegistration;
import com.hms.modules.dicom.service.HttpPacsClient;
class HttpPacsClientTest {

    private PacsProperties properties;
    private MockRestServiceServer server;
    private HttpPacsClient client;

    @BeforeEach
    void setUp() {
        properties = new PacsProperties();
        properties.setEnabled(true);
        properties.setBaseUrl("http://pacs.test");
        properties.setProvider("orthanc");
        properties.setAuthToken("secret-token");
        RestClient.Builder builder = RestClient.builder().baseUrl(properties.getBaseUrl());
        PacsClientConfiguration.configureBuilder(builder, properties);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new HttpPacsClient(builder.build(), properties);
    }

    @Test
    void createStudyReferencePostsRegistrationWithBearerToken() {
        server.expect(requestTo("http://pacs.test/studies"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer secret-token"))
                .andExpect(content().json("{\"accessionNumber\":\"RAD-1\",\"studyInstanceUid\":\"1.2.3\"}"))
                .andRespond(withSuccess("""
                        {"studyInstanceUid":"1.2.3","pacsStudyId":"PACS-1","pacsSystem":"orthanc"}
                        """, MediaType.APPLICATION_JSON));

        PacsStudyReference reference = client.createStudyReference(new PacsStudyRegistration(
                "RAD-1", "1.2.3", null, null, "CT", "CHEST", null));

        assertThat(reference.studyInstanceUid()).isEqualTo("1.2.3");
        assertThat(reference.pacsStudyId()).isEqualTo("PACS-1");
        assertThat(reference.pacsSystem()).isEqualTo("orthanc");
        server.verify();
    }

    @Test
    void createStudyReferenceFallsBackToProposedUidAndProvider() {
        server.expect(requestTo("http://pacs.test/studies"))
                .andRespond(withSuccess("{\"pacsStudyId\":\"PACS-2\"}", MediaType.APPLICATION_JSON));

        PacsStudyReference reference = client.createStudyReference(new PacsStudyRegistration(
                "RAD-2", "9.9.9", null, null, null, null, null));

        assertThat(reference.studyInstanceUid()).isEqualTo("9.9.9");
        assertThat(reference.pacsSystem()).isEqualTo("orthanc");
    }

    @Test
    void getStudyRetrievesMetadata() {
        server.expect(requestTo("http://pacs.test/studies/1.2.3"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"studyInstanceUid":"1.2.3","accessionNumber":"RAD-1","studyDescription":"CHEST","seriesCount":2}
                        """, MediaType.APPLICATION_JSON));

        PacsStudyMetadata metadata = client.getStudy("1.2.3");

        assertThat(metadata.studyDescription()).isEqualTo("CHEST");
        assertThat(metadata.seriesCount()).isEqualTo(2);
        server.verify();
    }

    @Test
    void getStudyMissingReturnsResourceNotFound() {
        server.expect(requestTo("http://pacs.test/studies/missing"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.getStudy("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getSeriesReturnsList() {
        server.expect(requestTo("http://pacs.test/studies/1.2.3/series"))
                .andRespond(withSuccess("""
                        [{"seriesInstanceUid":"1.1","seriesNumber":"1","modality":"CT","instanceCount":3},
                         {"seriesInstanceUid":"1.2","seriesNumber":"2","modality":"CT"}]
                        """, MediaType.APPLICATION_JSON));

        List<PacsSeriesMetadata> series = client.getSeries("1.2.3");

        assertThat(series).hasSize(2);
        assertThat(series.get(0).instanceCount()).isEqualTo(3);
    }

    @Test
    void getInstanceRetrievesSopMetadata() {
        server.expect(requestTo("http://pacs.test/series/1.1/instances/1.1.1"))
                .andRespond(withSuccess("""
                        {"sopInstanceUid":"1.1.1","instanceNumber":"1","pacsInstanceId":"INST-1",
                         "seriesInstanceUid":"1.1","storageReference":"pacs://study/1.1.1"}
                        """, MediaType.APPLICATION_JSON));

        PacsInstanceMetadata instance = client.getInstance("1.1", "1.1.1");

        assertThat(instance.pacsInstanceId()).isEqualTo("INST-1");
        assertThat(instance.storageReference()).isEqualTo("pacs://study/1.1.1");
    }

    @Test
    void getViewerUrlUsesConfiguredTemplateWithoutCallingPacs() {
        properties.setViewerUrlTemplate("https://viewer.test/study/{studyInstanceUid}?token=abc");

        String url = client.getViewerUrl("1.2.3");

        assertThat(url).isEqualTo("https://viewer.test/study/1.2.3?token=abc");
        server.verify();
    }

    @Test
    void getViewerUrlCallsPacsWhenNoTemplate() {
        server.expect(requestTo("http://pacs.test/studies/1.2.3/viewer"))
                .andRespond(withSuccess("{\"url\":\"https://viewer.test/x\"}", MediaType.APPLICATION_JSON));

        assertThat(client.getViewerUrl("1.2.3")).isEqualTo("https://viewer.test/x");
    }

    @Test
    void healthCheckReportsUpWhenReachable() {
        server.expect(requestTo("http://pacs.test/health")).andRespond(withStatus(HttpStatus.OK));

        PacsHealth health = client.healthCheck();

        assertThat(health.isUp()).isTrue();
    }

    @Test
    void healthCheckReportsDownWhenUnreachable() {
        server.expect(requestTo("http://pacs.test/health"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        PacsHealth health = client.healthCheck();

        assertThat(health.isUp()).isFalse();
    }

    @Test
    void unconfiguredClientFailsClosed() {
        PacsProperties disabled = new PacsProperties();
        disabled.setEnabled(false);
        HttpPacsClient unconfigured = new HttpPacsClient(RestClient.builder().build(), disabled);

        assertThatThrownBy(() -> unconfigured.getStudy("1.2.3"))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("not configured");
        assertThat(unconfigured.healthCheck().isUp()).isFalse();
    }

    @Test
    void serverErrorIsReportedAsUnavailable() {
        server.expect(requestTo("http://pacs.test/studies/1.2.3"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.getStudy("1.2.3"))
                .isInstanceOf(ExternalServiceException.class);
    }
}
