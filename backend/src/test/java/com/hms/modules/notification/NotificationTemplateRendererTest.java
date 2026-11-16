package com.hms.modules.notification;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.notification.dto.request.NotificationPayload;
import com.hms.modules.notification.entity.NotificationTemplate;
import com.hms.modules.notification.service.NotificationTemplateRenderer;
class NotificationTemplateRendererTest {

    private final NotificationTemplateRenderer renderer = new NotificationTemplateRenderer();

    private static NotificationTemplate template(String subject, String body) {
        NotificationTemplate template = new NotificationTemplate();
        template.setSubjectTemplate(subject);
        template.setBodyTemplate(body);
        return template;
    }

    @Test
    void replacesKnownPlaceholders() {
        NotificationPayload payload = renderer.render(
                template("Hello {{name}}", "Your appointment is on {{date}} at {{time}}"),
                Map.of("name", "Asha", "date", "2026-01-01", "time", "10:00"));

        assertThat(payload.title()).isEqualTo("Hello Asha");
        assertThat(payload.body()).isEqualTo("Your appointment is on 2026-01-01 at 10:00");
    }

    @Test
    void leavesUnknownPlaceholdersUnchanged() {
        NotificationPayload payload = renderer.render(template("Hi {{name}}", "Code {{otp}}"), Map.of());

        assertThat(payload.title()).isEqualTo("Hi {{name}}");
        assertThat(payload.body()).isEqualTo("Code {{otp}}");
    }

    @Test
    void escapesHtmlInBodyValuesButKeepsSubjectReadable() {
        NotificationPayload payload = renderer.render(
                template("Welcome {{name}}", "<p>{{name}}</p>"), Map.of("name", "A&B <Clinic>"));

        assertThat(payload.title()).isEqualTo("Welcome A&B <Clinic>");
        assertThat(payload.body()).isEqualTo("<p>A&amp;B &lt;Clinic&gt;</p>");
    }
}
