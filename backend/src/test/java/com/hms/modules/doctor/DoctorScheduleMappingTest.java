package com.hms.modules.doctor;

import jakarta.persistence.Column;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.entity.DoctorSchedule;
import com.hms.modules.master.entity.GenderMaster;
import com.hms.modules.organization.entity.HospitalSetting;
class DoctorScheduleMappingTest {

    @Test
    void scheduleFieldsUseJavaTypesCompatibleWithPostgresTypes() throws Exception {
        assertField("dayOfWeek", Short.class, "day_of_week", "SMALLINT");
        assertField("startTime", LocalTime.class, "start_time", "TIME");
        assertField("endTime", LocalTime.class, "end_time", "TIME");
    }

    @Test
    void approvedAndUnresolvedUniqueConstraintsRemainSeparated() throws Exception {
        assertThat(HospitalSetting.class.getDeclaredField("legalName")
                .getAnnotation(Column.class).nullable()).isFalse();
        assertThat(uniqueConstraints(GenderMaster.class)).isEmpty();
        assertThat(uniqueConstraints(DoctorProfile.class)).isEmpty();
    }

    private static UniqueConstraint[] uniqueConstraints(Class<?> entityType) {
        Table table = entityType.getAnnotation(Table.class);
        return table.uniqueConstraints();
    }

    private static void assertField(String fieldName, Class<?> javaType, String columnName,
                                    String columnDefinition) throws Exception {
        Field field = DoctorSchedule.class.getDeclaredField(fieldName);
        Column column = field.getAnnotation(Column.class);
        assertThat(field.getType()).isEqualTo(javaType);
        assertThat(column.name()).isEqualTo(columnName);
        assertThat(column.columnDefinition()).isEqualTo(columnDefinition);
    }
}
