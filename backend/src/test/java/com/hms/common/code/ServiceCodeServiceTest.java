package com.hms.common.code;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServiceCodeServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ServiceCodeService service = new ServiceCodeService(jdbc);

    @Test
    void formatsCategoryCodeFromBackendSequence() {
        when(jdbc.queryForObject("select nextval('ward_service_code_seq')", Long.class)).thenReturn(1L, 101L);
        assertThat(service.next("WRD")).isEqualTo("WRD001");
        assertThat(service.next("WRD")).isEqualTo("WRD101");
    }

    @Test
    void formatsIpdPackageCategoryCodeFromItsSequence() {
        when(jdbc.queryForObject("select nextval('ipd_package_category_code_seq')", Long.class)).thenReturn(1L);
        assertThat(service.next("IPC")).isEqualTo("IPC001");
    }

    @Test
    void rejectsUnrecognizedCategoryBeforeQuery() {
        assertThatThrownBy(() -> service.next("OTHER")).isInstanceOf(IllegalArgumentException.class);
    }
}
